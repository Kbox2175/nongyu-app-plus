#!/usr/bin/env python3
"""把 Gitee release-assets 分支上的安卓发布包登记到本机后端，并生成增量补丁。

由后端仓库 Gitee Go 流水线（deploy-app-* 标签触发）在生产服务器上执行。
本脚本只依赖标准库 + 服务器上的 curl / docker / psql / hdiffz / hpatchz。

输入：Gitee 客户端仓库 release-assets 分支的
  - app-user-release.apk
  - release.json
    {applicationId, versionCode, versionName, minSdk,
     minSupportedVersionCode, changelog, sha256, size}

流程：
  1. 校验 APK 的 sha256 与 size；
  2. 用服务器 .env 的 AUTH_KEY 临时签发一个 admin 会话（写入 sessions 后用完删除）；
  3. POST /admin/releases 登记整包（已存在 409 视为跳过）；
  4. 为最近 K=10 个旧版本生成 hdiffpatch 补丁（体积 >= 65% 跳过），
     并用 hpatchz 回放校验；补丁通过 POST /admin/releases/{to}/patches 上传；
  5. 维护 /opt/nongyu/apk-cache/{versionCode}.apk（旧包缺失时从 MinIO 拉回）。
"""

import base64
import hashlib
import hmac
import json
import os
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.parse
from pathlib import Path

APP_ID = "com.nongyu.appplus"
ENV_PATH = Path("/opt/nongyu/.env")
CACHE_DIR = Path("/opt/nongyu/apk-cache")
ASSETS_DIR = Path("/opt/nongyu/client-release-assets")
API_BASE = "http://127.0.0.1:3000"
CLIENT_GITEE = "https://gitee.com/drayee/nongyu-app-plus.git"
RECENT_K = 10
PATCH_MAX_PERCENT = 65
HDIFFZ = "/usr/local/bin/hdiffz"
HPATCHZ = "/usr/local/bin/hpatchz"
PG_CONTAINER = "nongyu-postgres"
MINIO_CONTAINER = "nongyu-minio"


def log(msg: str) -> None:
    print(f"[client-release] {msg}", flush=True)


def run(cmd, check=True, **kwargs):
    return subprocess.run(cmd, check=check, text=True, capture_output=True, **kwargs)


def parse_env(path: Path) -> dict:
    env = {}
    if not path.is_file():
        raise RuntimeError(f"缺少 {path}")
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        k = k.strip()
        v = v.strip().strip('"').strip("'")
        if k:
            env[k] = v
    return env


def psql(sql: str) -> str:
    res = subprocess.run(
        [
            "docker", "exec", PG_CONTAINER,
            "psql", "-U", "nongyu", "-d", "nongyu",
            "-v", "ON_ERROR_STOP=1", "-tA", "-F", "|", "-c", sql,
        ],
        text=True, capture_output=True,
    )
    if res.returncode != 0:
        raise RuntimeError(f"psql 失败: {res.stderr.strip()}")
    return res.stdout.strip()


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def mint_admin_session(env: dict):
    auth_key = env.get("AUTH_KEY", "")
    if not auth_key:
        raise RuntimeError("/opt/nongyu/.env 缺少 AUTH_KEY")
    # 取一个启用中的管理员账号（优先 superuser）
    row = psql(
        "SELECT id FROM users WHERE role >= 1 AND status = 1 "
        "ORDER BY role DESC, id ASC LIMIT 1"
    )
    if not row:
        raise RuntimeError("数据库里没有可用的管理员账号")
    user_id = int(row.splitlines()[0].strip())
    sid = secrets.token_hex(16)
    exp = int(time.time()) + 1800
    psql(
        "INSERT INTO sessions (id, user_id, scope, device_id, expires_at) "
        f"VALUES ('{sid}', {user_id}, 'admin', 'ci-client-release', to_timestamp({exp}))"
    )
    payload = json.dumps({"sid": sid, "exp": exp}, separators=(",", ":")).encode("utf-8")
    payload_b64 = b64url(payload)
    sig = hmac.new(auth_key.encode("utf-8"), payload_b64.encode("ascii"), hashlib.sha256).digest()
    token = payload_b64 + "." + b64url(sig)
    return token, sid


def drop_admin_session(sid: str) -> None:
    try:
        psql(f"DELETE FROM sessions WHERE id = '{sid}'")
    except Exception as exc:  # cleanup 不应掩盖主流程错误
        log(f"清理临时 admin 会话失败（忽略）：{exc}")


def curl_post(url: str, token: str, fields: dict, file_path: Path | None = None):
    cmd = [
        "curl", "-sS", "-w", "\n%{http_code}", "-X", "POST", url,
        "-H", f"Authorization: Bearer {token}",
    ]
    for k, v in fields.items():
        cmd += ["-F", f"{k}={v}"]
    if file_path is not None:
        cmd += ["-F", f"file=@{file_path}"]
    res = subprocess.run(cmd, text=True, capture_output=True)
    out = res.stdout
    body, _, code = out.rpartition("\n")
    try:
        code_int = int(code.strip())
    except ValueError:
        code_int = 0
    return code_int, body.strip(), res.stderr.strip()


def file_sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch_old_apk(env: dict, version_code: int) -> Path | None:
    target = CACHE_DIR / f"{version_code}.apk"
    if target.is_file() and target.stat().st_size > 0:
        return target
    rows = psql(
        "SELECT object_key FROM app_releases "
        f"WHERE app_id='{APP_ID}' AND version_code={version_code} LIMIT 1"
    )
    if not rows:
        log(f"旧版本 {version_code} 在数据库里没有记录，跳过")
        return None
    object_key = rows.splitlines()[0].strip()
    if not object_key:
        log(f"旧版本 {version_code} 缺少 object_key，跳过")
        return None
    user = env.get("MINIO_ACCESS_KEY") or env.get("MINIO_ROOT_USER") or "nongyu"
    secret = env.get("MINIO_SECRET_KEY") or env.get("MINIO_PASS", "")
    bucket = env.get("MINIO_BUCKET") or "nongyu"
    endpoint = env.get("MINIO_ENDPOINT") or "nongyu-minio:9000"
    if not secret:
        log("缺少 MINIO 凭据，无法取回旧 APK")
        return None
    host = (
        "http://"
        f"{urllib.parse.quote(user, safe='')}:{urllib.parse.quote(secret, safe='')}"
        f"@{endpoint}"
    )
    tmp = target.with_suffix(".apk.download")
    cmd = [
        "docker", "exec", "-e", f"MC_HOST_local={host}",
        MINIO_CONTAINER, "mc", "cat", f"local/{bucket}/{object_key}",
    ]
    with tmp.open("wb") as out:
        res = subprocess.run(cmd, stdout=out, stderr=subprocess.PIPE)
    if res.returncode != 0 or not tmp.is_file() or tmp.stat().st_size == 0:
        tmp.unlink(missing_ok=True)
        log(f"从 MinIO 取回旧版本 {version_code} 失败: {res.stderr.decode('utf-8', 'replace').strip()}")
        return None
    tmp.replace(target)
    log(f"已从 MinIO 回填缓存 {target.name}（{target.stat().st_size} B）")
    return target


def prune_cache(keep: int) -> None:
    files = []
    for f in CACHE_DIR.glob("*.apk"):
        m = re.fullmatch(r"(\d+)\.apk", f.name)
        if m:
            files.append((int(m.group(1)), f))
    files.sort(reverse=True)
    for _, f in files[keep:]:
        f.unlink(missing_ok=True)


def main() -> int:
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    env = parse_env(ENV_PATH)

    if ASSETS_DIR.exists():
        shutil.rmtree(ASSETS_DIR)
    log("拉取 release-assets 分支 ...")
    run([
        "git", "clone", "--depth", "1", "--branch", "release-assets",
        CLIENT_GITEE, str(ASSETS_DIR),
    ])

    meta = json.loads((ASSETS_DIR / "release.json").read_text(encoding="utf-8-sig"))
    app_id = str(meta.get("applicationId") or APP_ID)
    if app_id != APP_ID:
        raise RuntimeError(f"applicationId 不匹配: {app_id}")
    version_code = int(meta["versionCode"])
    version_name = str(meta["versionName"])
    min_sdk = int(meta.get("minSdk") or 26)
    min_supported = int(meta.get("minSupportedVersionCode") or 0)
    changelog = str(meta.get("changelog") or "")
    expected_sha = str(meta["sha256"]).lower()
    expected_size = int(meta["size"])

    apk_src = ASSETS_DIR / "app-user-release.apk"
    if not apk_src.is_file():
        raise RuntimeError("release-assets 分支缺少 app-user-release.apk")
    actual_sha = file_sha256(apk_src)
    actual_size = apk_src.stat().st_size
    if actual_sha != expected_sha or actual_size != expected_size:
        raise RuntimeError(
            f"APK 校验失败: sha={actual_sha} size={actual_size} "
            f"expected_sha={expected_sha} expected_size={expected_size}"
        )
    log(f"APK 校验通过: {version_name} (versionCode={version_code}, {actual_size} B, {actual_sha[:12]}...)")

    cached_new = CACHE_DIR / f"{version_code}.apk"
    shutil.copy2(apk_src, cached_new)

    token, sid = mint_admin_session(env)
    temp_dir = Path(tempfile.mkdtemp(prefix="nongyu-patch-"))
    try:
        # 1) 上传整包
        code, body, err = curl_post(
            f"{API_BASE}/admin/releases",
            token,
            {
                "applicationId": app_id,
                "versionCode": version_code,
                "versionName": version_name,
                "minSdk": min_sdk,
                "minSupportedVersionCode": min_supported,
                "changelog": changelog,
            },
            cached_new,
        )
        if code == 201:
            log(f"整包登记成功: {version_name} ({version_code})")
        elif code == 409:
            log(f"整包已存在（409），跳过登记: {version_code}")
        else:
            raise RuntimeError(f"整包登记失败 HTTP {code}: {body or err}")

        # 2) 为最近 K 个旧版本生成直达补丁
        rows = psql(
            "SELECT version_code, object_key FROM app_releases "
            f"WHERE app_id='{APP_ID}' AND version_code < {version_code} "
            f"ORDER BY version_code DESC LIMIT {RECENT_K}"
        )
        olds = []
        for line in rows.splitlines():
            parts = line.split("|", 1)
            if parts and parts[0].strip().isdigit():
                olds.append(int(parts[0].strip()))

        if not olds:
            log("没有更旧的版本，无需生成补丁")
        for old_vc in olds:
            old_apk = fetch_old_apk(env, old_vc)
            if old_apk is None:
                continue
            patch_path = temp_dir / f"{old_vc}-{version_code}.patch"
            res = subprocess.run(
                [HDIFFZ, "-f", str(old_apk), str(cached_new), str(patch_path)],
                text=True, capture_output=True,
            )
            if res.returncode != 0 or not patch_path.is_file():
                log(f"生成补丁 {old_vc}->{version_code} 失败: {res.stderr.strip()}")
                continue
            patch_size = patch_path.stat().st_size
            if patch_size * 100 >= actual_size * PATCH_MAX_PERCENT:
                log(f"补丁 {old_vc}->{version_code} 体积 {patch_size} >= 65% 整包，跳过")
                continue
            # 回放校验：补丁必须能还原出目标整包
            recon = temp_dir / f"{old_vc}-{version_code}.recon.apk"
            pres = subprocess.run(
                [HPATCHZ, str(old_apk), str(patch_path), str(recon)],
                text=True, capture_output=True,
            )
            ok = (
                pres.returncode == 0
                and recon.is_file()
                and file_sha256(recon) == actual_sha
            )
            recon.unlink(missing_ok=True)
            if not ok:
                log(f"补丁 {old_vc}->{version_code} 回放校验失败，跳过上传")
                patch_path.unlink(missing_ok=True)
                continue
            code, body, err = curl_post(
                f"{API_BASE}/admin/releases/{version_code}/patches",
                token,
                {
                    "applicationId": app_id,
                    "fromVersionCode": old_vc,
                    "algorithm": "hdiffpatch",
                },
                patch_path,
            )
            if code == 201:
                log(f"补丁已上传: {old_vc}->{version_code} ({patch_size} B)")
            elif code == 409:
                log(f"补丁已存在（409），跳过: {old_vc}->{version_code}")
            else:
                log(f"补丁上传失败 {old_vc}->{version_code} HTTP {code}: {body or err}")
            patch_path.unlink(missing_ok=True)

        prune_cache(RECENT_K + 2)
        log("完成")
        return 0
    finally:
        drop_admin_session(sid)
        shutil.rmtree(temp_dir, ignore_errors=True)


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:
        log(f"FAILED: {exc}")
        sys.exit(1)
