package io.github.gcbond.openhc.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import io.github.gcbond.openhc.BuildConfig
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.security.Guard
import io.github.gcbond.openhc.security.Vault
import kotlin.math.roundToInt

/** 作者、抖音号、项目地址都从密文取，安装包里不落明文。 */
private val AUTHOR_NAME: String get() = Vault.text(Vault.AUTHOR)
private val DOUYIN_ID: String get() = Vault.text(Vault.DOUYIN)
private val REPO_URL: String get() = Vault.text(Vault.REPO)
private val UPSTREAM_URL: String get() = Vault.text(Vault.UPSTREAM)

/**
 * 「关于」：先一句这个应用是什么，再是版本和屏幕自检，然后是作者与来源，最后「支持一下作者」。
 * 诊断这类排查用的东西也收在这里，首页和设置目录不再单独占一项。
 */
@Composable
internal fun AboutSection(onOpenReward: () -> Unit) {
    SettingsGroup("关于") {
        GroupRow(spacing = 6.dp) {
            RowTitle("HWCar")
            RowDescription("开源的华为手机投屏接收端，装在安卓车机上接收 HiCar 投屏，无线和 USB 两种连法都支持。")
            RowDescription("本应用为个人重制的独立版本，与华为、荣耀及各汽车厂商均无关联。")
        }
        GroupRow(spacing = 6.dp) {
            RowTitle("版本")
            RowDescription("${BuildConfig.VERSION_NAME}（versionCode ${BuildConfig.VERSION_CODE}）· 包名 com.hwcar.link")
        }
        CurrentScreenRow()
        AuthorRow()
        LicenseRow()
        IntegrityRow()
        SupportRow(onOpenReward)
    }
    // 更新单独一组：它是「做事」的入口，和上面「这是谁、什么版本」的说明分开。
    UpdateRow()
}

/**
 * 当前车机屏幕的实际像素和 dp，用来核对界面是按多大屏排的。
 *
 * 取的是窗口容器尺寸（[LocalWindowInfo]），不是 Configuration.screenWidthDp：
 * targetSdk 高了以后 screenWidthDp 已经把状态栏/导航栏扣掉、还取整到整 dp，
 * 车机上量出来会比真实屏幕小一圈，和"界面按实际屏幕自适应"的说法对不上。
 */
@Composable
private fun CurrentScreenRow() {
    val container = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val pxW = container.width
    val pxH = container.height
    val dpW = with(density) { pxW.toDp().value.roundToInt() }
    val dpH = with(density) { pxH.toDp().value.roundToInt() }
    GroupRow(spacing = 4.dp) {
        RowTitle("当前屏幕")
        RowDescription("$pxW × $pxH 像素 · $dpW × $dpH dp · ${density.density * 160f} dpi")
        RowDescription("界面按车机实际屏幕自适应，换车、换分辨率都不用改设置。")
    }
}

/** 作者、项目地址、原项目、抖音号：地址点了跳浏览器，抖音号点了复制。 */
@Composable
private fun AuthorRow() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    GroupRow(spacing = 6.dp) {
        RowTitle("作者与来源")
        InfoLine("作者", AUTHOR_NAME)
        InfoLine("项目地址", "github.com/wudaokun888-source/HWCar") {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, REPO_URL.toUri()))
            }.onFailure {
                Toast.makeText(context, "没有可用的浏览器，地址：$REPO_URL", Toast.LENGTH_LONG).show()
            }
        }
        InfoLine("原项目", "OpenHC（GPL-3.0）· github.com/GGBondLab/OpenHC") {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, UPSTREAM_URL.toUri()))
            }.onFailure {
                Toast.makeText(context, "没有可用的浏览器，地址：$UPSTREAM_URL", Toast.LENGTH_LONG).show()
            }
        }
        InfoLine("抖音号", DOUYIN_ID) {
            clipboard.setText(AnnotatedString(DOUYIN_ID))
            Toast.makeText(context, "抖音号已复制", Toast.LENGTH_SHORT).show()
        }
    }
}

/** 许可证：GPL-3.0，改动和再分发都要开源。 */
@Composable
private fun LicenseRow() {
    GroupRow(spacing = 6.dp) {
        RowTitle("许可证")
        InfoLine("协议", "GNU General Public License v3.0")
        RowDescription("本应用基于 OpenHC 修改，按 GPL-3.0 发布。再分发时须一并提供源码，并保留作者与来源说明。")
    }
}

/** 安装包自检：签名证书是不是本项目发布的那一份，换名重签的包在这里会露出来。 */
@Composable
private fun IntegrityRow() {
    val context = LocalContext.current
    val audit = remember(context) { Guard.audit(context) }
    GroupRow(spacing = 6.dp) {
        RowTitle("安装包校验")
        InfoLine("状态", audit.verdict)
        InfoLine("证书", Guard.readableCertificate(audit.certificate))
        InfoLine("校验库", if (Guard.nativeActive()) "本地校验已启用" else "本地校验未加载")
        RowDescription(
            if (audit.official) {
                "签名与本项目发布证书一致。"
            } else {
                "签名与本项目发布证书不一致，此包可能被改过包名或重新签名，建议从官方地址重新下载。"
            },
        )
    }
}

/** 一行「名称 — 内容」，带回调时右侧内容用强调色并可点。 */
@Composable
private fun InfoLine(label: String, value: String, onClick: (() -> Unit)? = null) {
    val compact = LocalCompact.current
    val click = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(click)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = UiType.rowDesc(compact),
            color = Palette.Muted,
            modifier = Modifier.width(if (compact) 76.dp else 88.dp),
        )
        Text(
            value,
            style = UiType.rowDesc(compact),
            color = if (onClick != null) Palette.Accent else Palette.Text,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 「支持一下作者」：一行说明加一个按钮，点开是微信赞赏码。 */
@Composable
private fun SupportRow(onClick: () -> Unit) {
    GroupRow(spacing = 8.dp) {
        RowTitle("支持一下作者")
        RowDescription("这个应用免费、无广告、不收集任何数据。觉得有用可以扫个微信赞赏码，纯粹是心意。")
        Box(Modifier.padding(top = 4.dp)) {
            PillButton("支持一下作者", onClick = onClick, primary = false)
        }
    }
}

/**
 * 赞赏码弹窗：整张卡片是正方形，二维码按剩余空间取正方形边长，任何屏幕上都能完整看到。
 * 钱直接到作者微信，不经过任何第三方平台。
 */
@Composable
internal fun RewardDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        // 不受系统默认弹窗宽度（约 320dp）限制，才能做成够大的正方形卡片。
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // 正方形卡片：边长取屏幕可用宽高的九成与 420dp 里最小的那个。
            val side = minOf(maxWidth * 0.9f, maxHeight * 0.9f, 420.dp).coerceAtLeast(200.dp)
            val small = side < 340.dp
            Column(
                Modifier
                    .size(side)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Palette.Raised)
                    .border(1.dp, Palette.CardBorder, RoundedCornerShape(28.dp))
                    .padding(if (small) 14.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (small) 6.dp else 8.dp),
            ) {
                Text("支持一下作者", style = UiType.status, color = Palette.Text)
                Text(
                    "微信扫码，金额随意",
                    style = UiType.rowDesc(false).copy(fontSize = 13.sp),
                    color = Palette.Muted,
                    textAlign = TextAlign.Center,
                )
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    // 二维码占满中间剩下的区域，白底留一圈边距，保证扫码识别。
                    val qr = minOf(maxWidth, maxHeight).coerceAtLeast(88.dp)
                    Box(
                        Modifier
                            .size(qr)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(qr * 0.045f),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.qr_reward),
                            contentDescription = "微信赞赏码",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                PillButton("关闭", onDismiss, primary = false)
            }
        }
    }
}
