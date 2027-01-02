package com.infodev.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.infodev.R
import com.infodev.ui.theme.BentoBorder

data class AndroidLogoSpec(
    @DrawableRes val resId: Int,
    val isSquare: Boolean
)

fun androidLogoForSdk(apiLevel: Int): AndroidLogoSpec = when (apiLevel) {
    26, 27 -> AndroidLogoSpec(R.drawable.logo_android_8, isSquare = true)
    28 -> AndroidLogoSpec(R.drawable.logo_android_9, isSquare = true)
    29 -> AndroidLogoSpec(R.drawable.logo_android_10, isSquare = false)
    30 -> AndroidLogoSpec(R.drawable.logo_android_11, isSquare = false)
    31, 32 -> AndroidLogoSpec(R.drawable.logo_android_12, isSquare = false)
    33 -> AndroidLogoSpec(R.drawable.logo_android_13, isSquare = false)
    34 -> AndroidLogoSpec(R.drawable.logo_android_14, isSquare = true)
    35 -> AndroidLogoSpec(R.drawable.logo_android_15, isSquare = true)
    36 -> AndroidLogoSpec(R.drawable.logo_android_16, isSquare = true)
    37 -> AndroidLogoSpec(R.drawable.logo_android_17, isSquare = true)
    else -> AndroidLogoSpec(R.drawable.logo_android_default, isSquare = true)
}

@DrawableRes
fun cpuLogoFor(socName: String, socVendor: String = "", socCode: String = ""): Int? {
    val hay = "$socName $socVendor $socCode".lowercase()
    return when {
        hay.contains("snapdragon") ||
            Regex("""\bsm[4678]\d{3}""").containsMatchIn(hay) -> R.drawable.logo_cpu_snapdragon
        hay.contains("qualcomm") || hay.contains("qcom") -> R.drawable.logo_cpu_qualcomm
        hay.contains("dimensity") || hay.contains("helio") ||
            hay.contains("mediatek") || Regex("""\bmt[68]\d{3}""").containsMatchIn(hay) -> R.drawable.logo_cpu_mediatek
        hay.contains("exynos") || hay.contains("samsung") -> R.drawable.logo_cpu_exynos
        hay.contains("tensor") || hay.contains("google") -> R.drawable.logo_cpu_tensor
        hay.contains("kirin") || hay.contains("hisilicon") -> R.drawable.logo_cpu_hisilicon
        hay.contains("unisoc") || hay.contains("spreadtrum") || hay.contains("tiger") -> R.drawable.logo_cpu_unisoc
        hay.contains("intel") -> R.drawable.logo_cpu_intel
        hay.contains("arm") -> R.drawable.logo_gpu_arm
        else -> null
    }
}

@DrawableRes
fun gpuLogoFor(gpuName: String, gpuVendor: String = ""): Int? {
    val hay = "$gpuName $gpuVendor".lowercase()
    return when {
        hay.contains("adreno") || hay.contains("qualcomm") -> R.drawable.logo_gpu_adreno
        hay.contains("mali") || hay.contains("immortalis") || hay.contains("arm") -> R.drawable.logo_gpu_arm
        hay.contains("xclipse") || hay.contains("radeon") || hay.contains("amd") -> R.drawable.logo_gpu_amd
        hay.contains("powervr") || hay.contains("imagination") || hay.contains("img") -> R.drawable.logo_gpu_powervr
        hay.contains("tegra") || hay.contains("geforce") || hay.contains("nvidia") -> R.drawable.logo_gpu_nvidia
        hay.contains("intel") -> R.drawable.logo_cpu_intel
        else -> null
    }
}

@Composable
fun BrandLogoBadge(
    @DrawableRes resId: Int,
    contentDescription: String,
    isSquare: Boolean = false,
    sizeDp: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(if (isSquare) 10.dp else 8.dp)
    val boxMod = if (isSquare) {
        modifier
            .size(sizeDp)
            .clip(shape)
            .background(Color(0xFFF4F7FB))
            .border(1.dp, BentoBorder, shape)
            .padding(4.dp)
    } else {
        modifier
            .height(sizeDp)
            .widthIn(min = sizeDp * 1.45f, max = sizeDp * 2.5f)
            .clip(shape)
            .background(Color(0xFFF4F7FB))
            .border(1.dp, BentoBorder, shape)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    }
    Box(
        modifier = boxMod,
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = if (isSquare) Modifier.size(sizeDp - 8.dp) else Modifier.height(sizeDp - 8.dp)
        )
    }
}
