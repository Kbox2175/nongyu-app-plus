# 统一身份认证图片验证码排查

基于 origin/master fcc1a836，原小组件两笔提交通过 git range-diff 核对一致。请求学校验证码时按失败环节显示底部提示，图片支持 JSON 转义及 Base64 换行。未修改认证地址或证书校验。

- testUserDebugUnitTest 共 1352 项，1351 通过，0 失败，SchoolRealBackendTest 跳过。
- assembleUserRelease 和 lintVitalUserRelease 通过。本机通过外部 Gradle 初始化脚本添加 .widgettest 包名后缀，使用本地测试签名，未配置 Firebase。
- Android 36 Team86 模拟器安装成功，统一身份认证页显示“验证码安全连接失败 · TLS”。电脑访问学校验证码接口同样在 TLS 握手阶段失败。
- 未验证真机失败原因、真实账号登录、课表同步及推送。团队测试后端为明文 HTTP。
