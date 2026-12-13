/**
 * 纯环带结构（从 haloflux/src/engine/ring.js + src/engine/index.js 单独摘出）
 *
 * 只保留「轮盘的环带结构」，用于视觉验证 / 后续复用为另一款轮盘布局：
 *   - 由内半径 R / 外半径 RO 定义的一条环形带（annulus）
 *   - 原项目的几何布局公式（圆心偏左、半径较大，因此只露出部分圆弧）
 *
 * 已剥离（不属于环带结构）：
 *   - 等分槽带：槽位划分、扇区填充、随机槽高/间隙/起始偏移
 *   - 旋转逻辑（ringMove / rotateToSlot / onBeat）与选盘对准 focus
 *   - 闪光闪烁、lighter 叠加发光、focus 光晕
 *   - 内外缘细线、刻度尺、瞄准点标记等所有线条
 *   - 12 种微型数据面板的文字与图形渲染
 *
 * 本文件零依赖、不使用 Math.random、不依赖 DOM（draw 只接收 ctx），
 * 可在浏览器与 Node（配合简易 ctx stub）中直接运行。
 *
 * @module ring-structure
 */

export const TAU = Math.PI * 2;

/** 逻辑画布尺寸：Android 竖屏 360×780（约 9:19.5，对应墨刀原型 402×874 比例）。 */
export const LOGICAL_W = 360;
export const LOGICAL_H = 780;

/**
 * 参考墨刀「画布-演示.html」的布局：圆心偏左、圆大部在画面外，
 * 右侧只露出一段弧；其余区域留给背景与卡片。
 * 原型 402x874：left:-251,width:633 → 圆心 x≈65(16%H), r≈316(79%W)
 *
 * @param {number} W 视口宽
 * @param {number} H 视口高
 * @param {number} [ringWidth=1] 环带厚度系数
 */
export function deriveGeometry(W, H, ringWidth = 1) {
  // 圆心纵向保持参考位置（≈56%H）；环带中心半径不变、厚度约 4px。
  const cy = H * 0.56;
  const baseMid = Math.min(W * 0.79, H * 1.45) * 0.96 + Math.max(80, Math.min(220, W * 0.09)) / 2;
  const half = 2 * ringWidth;

  // 环带整体左移：让「中部卡片右顶角」恰好落在环带中心线上（像转盘指针）。
  // 卡片几何（见 index.html .card2）：右顶角 = (left+width, top)
  const cardRight = W * (0.373 + 0.498);
  const cardTop = H * 0.408;
  const dx = Math.sqrt(Math.max(0, baseMid * baseMid - (cy - cardTop) * (cy - cardTop)));
  const cx = cardRight - dx;

  const R = baseMid - half;
  const RO = baseMid + half;
  return { cx, cy, R, RO, band: RO - R, mid: baseMid };
}

/** 默认环带颜色；仅填色，无渐变、无发光、无描边。 */
const DEFAULTS = {
  bandFill: '#161b23'   // 视觉验证用的中性灰蓝，便于看清环带；可覆盖
};

/**
 * 创建纯环带结构实例。
 * @param {object} [options] 覆盖 DEFAULTS（如 { bandFill: '#0e1116' }）
 */
export function createRingStructure(options = {}) {
  const cfg = { ...DEFAULTS, ...options };

  let R = 0;
  let RO = 0;

  /** 设定环的内外半径。 */
  function build(innerR, outerR) {
    R = innerR;
    RO = outerR;
    return getState();
  }

  /**
   * 绘制环带：一条纯色 annulus，仅一次 fill('evenodd')。
   * 不描边、不发光、不旋转、不切分、不写文字、不贴图。
   *
   * @param {CanvasRenderingContext2D} ctx
   * @param {{cx:number,cy:number,R?:number,RO?:number,fill?:string}} view
   */
  function draw(ctx, view = {}) {
    const cx = view.cx ?? 0;
    const cy = view.cy ?? 0;
    const rIn = view.R ?? R;
    const rOut = view.RO ?? RO;
    if (!(rOut > rIn)) return;

    ctx.beginPath();
    ctx.arc(cx, cy, rOut, 0, TAU);
    ctx.arc(cx, cy, rIn, 0, TAU, true);
    ctx.fillStyle = view.fill || cfg.bandFill;
    ctx.fill('evenodd');
  }

  /**
   * 绘制环带最右端的小箭头（墨刀原型里的纸飞机指针，水平翻转后朝左）。
   * 「环带与箭头像转盘」——箭头停在环带右端，指向环带上的卡片角。
   * 不参与环状结构，仅作定位标记，可由调用方单独决定是否绘制。
   *
   * @param {CanvasRenderingContext2D} ctx
   * @param {{cx:number,cy:number,fill?:string,size?:number}} view
   */
  function drawPointer(ctx, view = {}) {
    const cx = view.cx ?? 0;
    const cy = view.cy ?? 0;
    const rMid = view.R ?? R;
    const size = view.size ?? 20;
    const x = cx + rMid;                 // 环带中心半径的最右端
    const y = cy;
    const k = size / 24;                 // 原型 path 在 24x24 坐标系中
    ctx.save();
    ctx.translate(x, y);
    // Material send icon path, mirrored horizontally -> arrow points left
    ctx.scale(-k, k);
    ctx.beginPath();
    ctx.moveTo(2.01, 21);
    ctx.lineTo(23, 12);
    ctx.lineTo(2.01, 3);
    ctx.lineTo(2, 10);
    ctx.lineTo(15, 12);
    ctx.lineTo(2, 14);
    ctx.closePath();
    ctx.fillStyle = view.fill || '#101010';
    ctx.fill();
    ctx.restore();
    return { x, y, size };
  }

  function getState() {
    return { R, RO, band: RO - R };
  }

  return {
    build,
    draw,
    drawPointer,
    getState,
    get innerRadius() { return R; },
    get outerRadius() { return RO; },
    get bandWidth() { return RO - R; },
    set fill(v) { cfg.bandFill = v; }
  };
}

export default createRingStructure;
