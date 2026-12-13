/**
 * 轮盘丝滑菜单核心逻辑（参照 CSDN《LVGL轮盘丝滑菜单实现》重构）。
 *
 * 帖子里的三个核心点，全部做成纯计算、零依赖、无 DOM：
 *   1. 圆周排布 + 单一角度变量 g_angle（items 按 cos/sin 落在半径 R 上）
 *   2. atan2 拖动 + 跨 180° 边界差值修正（diff>180 减 360，diff<-180 加 360）
 *   3. 松手 ease_out 吸附到最近项（snap = 360/ITEM_NUM），算出选中索引
 *
 * 本项目附加约束：每个 item 像摩天轮小舱——只公转、不自转（orientation 恒 0）。
 *
 * @module wheel-core
 */

export const TAU = Math.PI * 2;
const RAD2DEG = 180 / Math.PI;
const DEG2RAD = Math.PI / 180;

/** 缓出曲线（对应 LVGL lv_anim_path_ease_out）。 */
export const easeOut = (t) => 1 - Math.pow(1 - t, 3);

/**
 * @param {object} opts
 * @param {number} opts.cx,opts.cy   轮盘圆心（屏幕坐标）
 * @param {number} opts.radius       菜单项公转半径
 * @param {number} opts.count        菜单项数量 N（snap = 360/N）
 * @param {number} [opts.snapMs=400] 吸附动画时长（毫秒）
 */
export function createWheelCore({ cx, cy, radius, count, snapMs = 400 } = {}) {
  if (!count || count < 1) throw new Error('wheel-core: count required');

  let angle = 0;                 // 单一角度变量（度），对应帖子 g_angle
  let lastPointAngle = null;     // 上一次触点方向角（度）
  let anim = null;               // 吸附动画 {from,to,start,duration}

  /** 触点相对圆心的方向角（度，-180~180）。 */
  function pointAngle(px, py) {
    return Math.atan2(py - cy, px - cx) * RAD2DEG;
  }

  /** 把角度差拉回 -180~180（帖子的边界处理，轮盘不跳变的关键）。 */
  function wrapDiff(d) {
    if (d > 180) d -= 360;
    if (d < -180) d += 360;
    return d;
  }

  /** 按下：记录触点方向角。 */
  function press(px, py) {
    lastPointAngle = pointAngle(px, py);
    anim = null;                 // 打断进行中的吸附
  }

  /** 拖动：累加 atan2 差值到 g_angle。 */
  function drag(px, py) {
    const cur = pointAngle(px, py);
    if (lastPointAngle == null) { lastPointAngle = cur; return; }
    angle += wrapDiff(cur - lastPointAngle);
    lastPointAngle = cur;
  }

  /** 松手：计算最近吸附角并启动 ease_out 动画。 */
  function release(now = 0) {
    lastPointAngle = null;
    const snap = 360 / count;
    let mod = angle % snap;
    if (mod < 0) mod += snap;
    let target = angle - mod;
    if (mod > snap / 2) target += snap;
    anim = { from: angle, to: target, start: now, duration: snapMs };
    return target;
  }

  /** 推进动画（now 为毫秒时钟）。返回当前角度。 */
  function update(now) {
    if (anim) {
      const t = Math.min(1, (now - anim.start) / anim.duration);
      angle = anim.from + (anim.to - anim.from) * easeOut(t);
      if (t >= 1) { angle = anim.to; anim = null; }
    }
    return angle;
  }

  /** 取第 i 个菜单项当前位姿：公转 + 方向恒定。 */
  function getPose(i) {
    const base = i * (360 / count);
    const a = (base + angle) * DEG2RAD;
    return {
      x: cx + Math.cos(a) * radius,
      y: cy + Math.sin(a) * radius,
      angle: base + angle,
      orientation: 0            // 摩天轮小舱：不自转
    };
  }

  /** 当前选中项索引（指示器指向 0°，取最靠近 0° 的项）。 */
  function selectedIndex() {
    const snap = 360 / count;
    let sel = Math.round(-angle / snap) % count;
    if (sel < 0) sel += count;
    return sel;
  }

  function getState() {
    return { cx, cy, radius, count, angle, snap: 360 / count,
      dragging: lastPointAngle != null, animating: !!anim, selected: selectedIndex() };
  }

  return {
    press, drag, release, update, getPose, selectedIndex, getState,
    pointAngle, wrapDiff,
    get angle() { return angle; }
  };
}

export default createWheelCore;
