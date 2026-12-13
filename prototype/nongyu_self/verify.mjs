/**
 * 无头验证：环带结构 + 摩天轮式旋转后端。
 *   node nongyu_self/verify.mjs
 */
import { createRingStructure, deriveGeometry, LOGICAL_W, LOGICAL_H } from './ring-structure.js';
import { createCarouselBackend } from './carousel-backend.js';

let failures = 0;
function check(name, cond, extra) {
  if (cond) console.log(`  ok   ${name}`);
  else { failures++; console.log(`  FAIL ${name}${extra ? ' — ' + extra : ''}`); }
}

function makeCtx() {
  const calls = { beginPath: 0, arc: 0, closePath: 0, fill: 0, stroke: 0, fillText: 0, drawImage: 0 };
  const noop = () => {};
  const ctx = {
    __calls: calls,
    fillStyle: '#000', strokeStyle: '#000', lineWidth: 1, font: '',
    globalAlpha: 1, globalCompositeOperation: 'source-over',
    beginPath: () => { calls.beginPath++; }, arc: () => { calls.arc++; },
    closePath: () => { calls.closePath++; }, fill: () => { calls.fill++; },
    stroke: () => { calls.stroke++; }, fillText: () => { calls.fillText++; },
    drawImage: () => { calls.drawImage++; },
    moveTo: noop, lineTo: noop, rect: noop, clip: noop,
    save: noop, restore: noop, translate: noop, rotate: noop, scale: noop,
    setTransform: noop, clearRect: noop, fillRect: noop,
    createRadialGradient: () => ({ addColorStop: noop }),
    createLinearGradient: () => ({ addColorStop: noop })
  };
  return ctx;
}

// ---------- 环带结构 ----------
check('逻辑画布为竖屏', LOGICAL_W === 360 && LOGICAL_H === 780 && LOGICAL_H > LOGICAL_W);
const g = deriveGeometry(LOGICAL_W, LOGICAL_H);
check('圆心已左移（< 原 16%W）', g.cx < LOGICAL_W * 0.16, `cx=${g.cx}`);
check('圆心 y 偏下 (56%，参照墨刀)', Math.abs(g.cy - LOGICAL_H * 0.56) < 1e-9, `cy=${g.cy}`);
const cardRight = LOGICAL_W * (0.373 + 0.498), cardTop = LOGICAL_H * 0.408;
const dCard = Math.hypot(cardRight - g.cx, cardTop - g.cy);
check('卡片右顶角落在环带上', Math.abs(dCard - g.mid) < 0.5, `d=${dCard.toFixed(2)} mid=${g.mid.toFixed(2)}`);
check('环带厚度约 4px', Math.abs(g.band - 4) < 1e-9, `band=${g.band}`);
check('外半径大于内半径', g.RO > g.R, `RO=${g.RO},R=${g.R}`);
check('左侧超出画面（只露部分弧）', g.cx - g.RO < 0);
check('环带右端在屏内（左移后不超屏）', g.cx + g.RO < LOGICAL_W && g.cx + g.RO > LOGICAL_W * 0.85,
  `right=${(g.cx + g.RO).toFixed(0)}`);

const ring = createRingStructure();
ring.build(g.R, g.RO);
const st = ring.getState();
check('build 半径正确', st.R === g.R && st.RO === g.RO);
check('环带宽度正确', Math.abs(ring.bandWidth - (g.RO - g.R)) < 1e-9);
const ctx = makeCtx();
ring.draw(ctx, { cx: g.cx, cy: g.cy });
check('环带由两次 arc 组成', ctx.__calls.arc === 2, `arc=${ctx.__calls.arc}`);
check('仅一次 fill', ctx.__calls.fill === 1, `fill=${ctx.__calls.fill}`);
check('不调用 stroke（无线条）', ctx.__calls.stroke === 0);
check('不绘制文字（无面板）', ctx.__calls.fillText === 0);
check('不使用 drawImage（无贴图）', ctx.__calls.drawImage === 0);
ring.fill = '#0e1116'; ring.draw(ctx, { cx: g.cx, cy: g.cy });
check('fill 颜色可覆盖', ctx.fillStyle === '#0e1116');
const before = ctx.__calls.fill;
const ptr = ring.drawPointer(ctx, { cx: g.cx, cy: g.cy, R: g.mid, size: 22 });
check('箭头落点 = 圆心 + 中心半径', Math.abs(ptr.x - (g.cx + g.mid)) < 1e-9);
check('箭头 fill 一次', ctx.__calls.fill === before + 1);
check('箭头在画面内', ptr.x < LOGICAL_W && ptr.x > 0, `x=${ptr.x.toFixed(1)}`);
check('几何完全确定（无随机）', JSON.stringify(deriveGeometry(360, 780)) === JSON.stringify(deriveGeometry(360, 780)));

// ---------- 摩天轮旋转后端（5 卡片 + 出屏重生） ----------
const angles5 = [-1.04, -0.35, 0.30, 1.03, Math.PI];
const car = createCarouselBackend({
  cx: 100, cy: 200, radius: 80, angles: angles5, omega: 1,
  viewport: { w: 360, h: 780 }, spawnAngle: -Math.PI / 2
});
check('卡片数为 5', car.getState().count === 5);
const p0 = car.getPose(0);
check('初始位姿在圆上', Math.abs(Math.hypot(p0.x - 100, p0.y - 200) - 80) < 1e-9, JSON.stringify(p0));
check('初始朝向为 0（不自转）', p0.orientation === 0);
check('命名 card_01..05', car.getPose(0).name === 'card_01' && car.getPose(4).name === 'card_05');
car.update(1); // omega=1 → 旋转 1 弧度
const p1 = car.getPose(0);
check('update 后角度递增', Math.abs(p1.angle - (-1.04 + 1)) < 1e-9, `angle=${p1.angle}`);
check('公转后仍在圆上', Math.abs(Math.hypot(p1.x - 100, p1.y - 200) - 80) < 1e-9);
check('朝向始终为 0', car.getPose(1).orientation === 0 && car.getPose(4).orientation === 0);
check('索引负数环绕正确', Math.abs(car.getPose(-1).angle - car.getPose(4).angle) < 1e-9);

// 出屏重生：把某张卡片转到屏外，update 后应回到圆顶端 spawnAngle
const cyc = createCarouselBackend({
  cx: 23.9, cy: 436.8, radius: 214, angles: [0, 1, 2, 3, 4], omega: 0,
  viewport: { w: 360, h: 780 }, spawnAngle: -Math.PI / 2
});
// 强制某 slot 位于屏幕右侧外（角度 0 时 x=237.9 仍在屏内；角度使 x>390 需 cos≈1.7 不可能，
// 用 y 方向：cy+radius*sin(a)>810 → sin(a)>1.74 不可能。圆心偏左、半径214 时卡片中心永不出屏，
// 因此这里直接构造一个小视口来触发重生逻辑。
const tiny = createCarouselBackend({
  cx: 0, cy: 0, radius: 100, angles: [0], omega: 0,
  viewport: { w: 50, h: 50 }, spawnAngle: -Math.PI / 2
});
tiny.update(0.016); // 角度0 → 点(100,0)，x>50+30 出屏
check('出屏后从圆顶端重生', Math.abs(tiny.getPose(0).angle - (-Math.PI / 2)) < 1e-9,
  `angle=${tiny.getPose(0).angle}`);

car.setOmega(0.5); car.update(2);
check('setOmega 生效', Math.abs(car.angle - 2) < 1e-9, `angle=${car.angle}`);
const st2 = car.getState();
check('后端状态含圆心/半径/角度', st2.cx === 100 && st2.radius === 80 && st2.count === 5);

console.log(`\n${failures ? 'FAILED ' + failures + ' check(s)' : 'ALL PASSED'}`);
process.exit(failures ? 1 : 0);
