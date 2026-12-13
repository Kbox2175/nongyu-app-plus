/**
 * 摩天轮式旋转后端（极简，纯计算，无 DOM）。
 *
 * 以环带圆心为圆心，5 张卡片（card_01..card_05）的中心落在同一圆上，
 * 整体随时间自然旋转；卡片只公转、不自转（orientation 恒为 0）。
 * 任一张卡片中心完全转出屏幕后，自动从圆顶端对称位置重生一张，
 * 保证可见区域始终有卡片（不会出现"可见区无卡片"的空档）。
 *
 * 明确不做：触摸/滑动检测与响应、渲染、UI 操作。
 *
 * @module carousel-backend
 */

export const TAU = Math.PI * 2;

/**
 * @param {object} opts
 * @param {number} opts.cx,opts.cy     圆心
 * @param {number} opts.radius         卡片公转半径
 * @param {number[]} opts.angles       5 张卡片的初始角（弧度，静止时自上而下 card_01..05）
 * @param {number} [opts.omega]        自然角速度（弧度/秒），默认 0.18
 * @param {{w:number,h:number}} [opts.viewport] 视口尺寸，用于判断卡片是否出屏
 * @param {number} [opts.spawnAngle]   重生角（默认 -π/2，圆的正上方）
 */
export function createCarouselBackend({
  cx, cy, radius, angles, omega = 0.18,
  viewport = { w: 360, h: 780 },
  spawnAngle = -Math.PI / 2
} = {}) {
  if (!Array.isArray(angles) || !angles.length) throw new Error('carousel: angles required');

  let angle = 0;                       // 累计自然旋转角
  const slots = angles.slice();        // 每张卡片当前公转角（不含累计 angle）
  const n = slots.length;
  const margin = 30;                   // 卡片中心出屏判定余量（半宽+半高≈130，用更保守的中心判定）

  /** 卡片中心是否完全转出屏外。 */
  function offscreen(a) {
    const x = cx + Math.cos(a) * radius;
    const y = cy + Math.sin(a) * radius;
    return x < -margin || x > viewport.w + margin || y < -margin || y > viewport.h + margin;
  }

  /** 推进一个时间步（秒）：自然旋转 + 出屏重生。 */
  function update(dt) {
    if (!Number.isFinite(dt)) return;
    angle += omega * dt;
    for (let i = 0; i < n; i++) {
      // 当前实际角 = slot 角 + 累计角；出屏则从圆顶端重生
      if (offscreen(slots[i] + angle)) {
        // 让 slot 角 = 重生角 - 累计角，使实际角回到 spawnAngle
        slots[i] = spawnAngle - angle;
      }
    }
  }

  /**
   * 取第 i 张卡片当前位姿。
   * @returns {{x,y,angle,orientation,index,name}}
   */
  function getPose(i) {
    const idx = ((i % n) + n) % n;
    const a = slots[idx] + angle;
    return {
      x: cx + Math.cos(a) * radius,
      y: cy + Math.sin(a) * radius,
      angle: a,
      orientation: 0,
      index: idx,
      name: 'card_' + String(idx + 1).padStart(2, '0')
    };
  }

  function getState() {
    return {
      cx, cy, radius, omega, angle,
      count: n,
      slots: slots.slice(),
      spawnAngle,
      viewport: { ...viewport }
    };
  }

  function setOmega(v) { if (Number.isFinite(v)) omega = v; }

  return {
    update, getPose, getState, setOmega,
    get angle() { return angle; },
    get radius() { return radius; }
  };
}

export default createCarouselBackend;
