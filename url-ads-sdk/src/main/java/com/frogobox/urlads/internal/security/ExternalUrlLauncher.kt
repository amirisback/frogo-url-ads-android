package com.frogobox.urlads.internal.security

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdsConfig

internal sealed class ExternalLaunchResult {
    data class Launched(val normalizedUrl: String) : ExternalLaunchResult()
    data class Failed(val error: UrlAdError) : ExternalLaunchResult()
}

/**
 * Safely launches validated URLs in an external browser without `Intent.parseUri`
 * or URI grant flags, blocking prohibited executable/archive download URLs (TM-06).
 */
internal object ExternalUrlLauncher {

    internal fun validateLaunchTarget(targetUrl: String, config: UrlAdsConfig): UrlValidationResult {
        val validation = UrlSanitizer.validate(targetUrl, config)
        if (validation !is UrlValidationResult.Valid) {
            return validation
        }
        if (UrlSanitizer.isBlockedDownload(validation.normalizedUrl, null)) {
            return UrlValidationResult.Invalid("Prohibited executable/archive download URL")
        }
        return validation
    }

    fun launch(context: Context, targetUrl: String, config: UrlAdsConfig): ExternalLaunchResult {
        val validation = validateLaunchTarget(targetUrl, config)
        if (validation !is UrlValidationResult.Valid) {
            val reason = (validation as UrlValidationResult.Invalid).reason
            return ExternalLaunchResult.Failed(
                UrlAdError(
                    code = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Blocked unsafe click URL: $reason"
                )
            )
        }

        val browserIntent = Intent(
            Intent.ACTION_VIEW,
            validation.normalizedUrl.toUri().normalizeScheme()
        ).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(browserIntent)
            ExternalLaunchResult.Launched(validation.normalizedUrl)
        } catch (e: ActivityNotFoundException) {
            ExternalLaunchResult.Failed(
                UrlAdError(
                    code = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "No external browser available to open ad URL",
                    cause = e
                )
            )
        } catch (e: SecurityException) {
            ExternalLaunchResult.Failed(
                UrlAdError(
                    code = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Permission denied launching external browser",
                    cause = e
                )
            )
        }
    }
}
