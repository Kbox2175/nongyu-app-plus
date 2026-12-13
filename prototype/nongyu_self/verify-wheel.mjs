/**
 * 轮盘核心逻辑无头验证（参照 LVGL 轮盘丝滑菜单帖子的三个核心点）。
 *   node nongyu_self/verify-wheel.mjs
 */
import { createWheelCore, easeOut } from './wheel-core.js';

let failures = 0;
function check(name, cond, extra) {
  if (cond) console.log(`  ok   ${name}`);
  else { failures++; console.log(`  FAIL ${name}${extra ? ' — ' + extra : ''}`); }
}

const core = createWheelCore({ cx: 160, cy: 160, radius: 100, count: 8, snapMs: 400 });

// 1) 圆周排布：各项到圆心距离 = radius
for (let i = 0; i < 8; i++) {
  const p = core.getPose(i);
  const d = Math.hypot(p.x - 160, p.y - 160);
  check(`item${i} 落在圆周上`, Math.abs(d - 100) < 1e-9, `d=${d.toFixed(3)}`);
}
check('方向恒定（不自转）', core.getPose(3).orientation === 0);

// 2) atan2 边界处理：跨 180° 差值不跳变
check('wrapDiff 跨 +180 修正', core.wrapDiff(179 - (-179)) === -2,
  `${core.wrapDiff(358)}`);
check('wrapDiff 跨 -180 修正', core.wrapDiff(-179 - 179) === 2);
check('wrapDiff 普通差不变', core.wrapDiff(30) === 30);

// 模拟一次拖动：从 170° 拖到 -170°（顺时针跨边界 20°）
core.press(160 + 100 * Math.cos(170 * Math.PI / 180), 160 + 100 * Math.sin(170 * Math.PI / 180));
core.drag(160 + 100 * Math.cos(-170 * Math.PI / 180), 160 + 100 * Math.sin(-170 * Math.PI / 180));
check('跨边界拖动角度 +20 而非 -340', Math.abs(core.angle - 20) < 1e-6, `angle=${core.angle}`);

// 3) ease_out 吸附：松手后吸附到 360/8=45 的整数倍
check('easeOut(0)=0, easeOut(1)=1', easeOut(0) === 0 && Math.abs(easeOut(1) - 1) < 1e-9);
const target = core.release(1000);
check('吸附目标为 45 的整数倍', Math.abs(target % 45) < 1e-9, `target=${target}`);
check('近 20° 吸附到 0° 或 45°（取最近）', target === 0 || target === 45, `target=${target}`);
core.update(1400); // release(1000) + 400ms = 1400，动画完成
check('动画完成后角度=目标', Math.abs(core.angle - target) < 1e-9, `angle=${core.angle}`);
check('动画结束后不再 animating', core.getState().animating === false);

// 选中索引：角度 0 时，close to 0° 的项（索引 0）
check('吸附到 0° 时选中 0', core.selectedIndex() === 0, `sel=${core.selectedIndex()}`);

// 再吸附一次：拖 100° 松手应到 90°
core.press(160 + 100, 160);                       // 触点 0°
core.drag(160 + 100 * Math.cos(100 * Math.PI / 180), 160 + 100 * Math.sin(100 * Math.PI / 180));
const t2 = core.release(2000);
check('100° 吸附到 90°', Math.abs(t2 - 90) < 1e-9, `target=${t2}`);

// 单菜单计数边界
const one = createWheelCore({ cx: 0, cy: 0, radius: 50, count: 1 });
check('count=1 时 snap=360', one.getState().snap === 360);

// 新原型几何自洽：5 项吸附到 0°（箭头）时，选中项正落在箭头方向
const geo = createWheelCore({ cx: 23.9, cy: 436.8, radius: 181, count: 5 });
geo.drag(23.9 + 181, 436.8);      // 从 0° 触点
geo.release(0); geo.update(500);  // 吸附到最近 snap
const sel = geo.selectedIndex();
const pose = geo.getPose(sel);
const dx = pose.x - 23.9, dy = pose.y - 436.8;
check('选中项落在箭头方向(0°)', Math.abs(dy) < 1e-6 && dx > 0,
  `sel=${sel} dx=${dx.toFixed(2)} dy=${dy.toFixed(2)}`);

console.log(`\n${failures ? 'FAILED ' + failures + ' check(s)' : 'ALL PASSED'}`);
process.exit(failures ? 1 : 0);
