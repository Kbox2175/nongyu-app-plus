package com.nongyu.appplus.secondclass.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.secondclass.model.SecondClassActivityContact

/**
 * 底部常驻条：「复制活动群号并跳转 QQ 报名」。
 *
 * ## 显示规则（维护者定）
 * - **有群号**：显示整条 + 按钮
 * - **没有群号**：整条**不显示**（不是置灰）。实测 86.4% 的活动有群号，
 *   其余 13.6% 没有；[SecondClassActivityContact.primaryGroupNo] 为 null 时调用方
 *   直接不组合这个 Composable 即可，本组件内部再兜一层空判断。
 *
 * ## 点击行为
 * 1. 复制群号到剪贴板
 * 2. 尝试拉起 QQ 加群页（`mqqapi://card/show_pslcard?...card_type=group`）
 * 3. 若设备没装 QQ / 无处理者，退回 `mqq://`，再退 `https://qun.qq.com`，
 *    都不行则静默（群号已复制，用户可手动搜）
 */
@Composable
fun SecondClassActivityQqBar(
    contact: SecondClassActivityContact,
    isNight: Boolean,
    uiScale: Float,
    panelBg: Color,
    panelBorder: Color,
    titleColor: Color,
    subColor: Color,
    brandColor: Color,
) {
    val groupNo = contact.primaryGroupNo ?: return
    val context = LocalContext.current
    val btnText = "复制活动群号并跳转 QQ 报名"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(panelBg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "活动群号",
                color = subColor,
                fontSize = (11f * uiScale).sp,
            )
            Text(
                text = groupNo,
                color = brandColor,
                fontSize = (14f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(brandColor)
                .clickable {
                    copy(context, groupNo)
                    openQqGroup(context, groupNo)
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = btnText,
                color = Color.White,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("活动群号", text))
}

/** 复制活动群号并尝试拉起 QQ 加群页（供「报名时间临近」弹窗复用同一行为）。 */
fun copyAndOpenQqGroup(context: Context, groupNo: String) {
    copy(context, groupNo)
    openQqGroup(context, groupNo)
}

/**
 * 拉起 QQ 加群页；失败时逐级回落。
 *
 * 顺序：`mqqapi`（加群卡片）→ `mqq://`（QQ 主界面，用户自己搜群号）→ 提示未检测到 QQ。
 * 每一步都先 `resolveActivity`，避免用 `startActivity` 抛
 * `ActivityNotFoundException` 把页面搞崩。
 *
 * 注意：Android 11+ 包可见性限制下，`resolveActivity` 只有在
 * `AndroidManifest.xml` 的 `<queries>` 里声明了 QQ 包名与 `mqqapi`/`mqq` scheme
 * 才看得到 QQ；漏声明时这里会误判为「没装 QQ」并静默失败。
 */
private fun openQqGroup(context: Context, groupNo: String) {
    val candidates = listOf(
        "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$groupNo&card_type=group&source=qrcode",
        "mqq://",
    )
    for (url in candidates) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }
    showTextToast(context, "未检测到 QQ，活动群号已复制：$groupNo")
}
