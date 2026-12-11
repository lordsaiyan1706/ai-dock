package com.aidock.provider

import com.aidock.data.IconStyle
import com.aidock.data.LaunchMode
import com.aidock.data.ProviderConfig

/** A provider as the user has configured it: the static [spec] merged with the user's [config]. */
data class Provider(val spec: ProviderSpec, val config: ProviderConfig) {
    val id: String get() = spec.id
    val name: String get() = config.displayName?.takeIf { it.isNotBlank() }?.trim() ?: spec.defaultName
    val packageName: String get() = spec.packageName
    val fallbackUrl: String get() = spec.fallbackUrl
    val enabled: Boolean get() = config.enabled
    val sortOrder: Int get() = config.sortOrder
    val icon: Int get() = spec.icon
    val launchMode: LaunchMode get() = config.launchMode
    val iconStyle: IconStyle get() = config.iconStyle

    /** True when the icon should be tinted with the foreground colour rather than keep its own. */
    val tintIcon: Boolean
        get() = iconStyle == IconStyle.MONOCHROME || spec.brandColoring == BrandColoring.FOREGROUND
}
