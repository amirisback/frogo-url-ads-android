package com.frogobox.urlads.internal.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frogobox.urlads.R
import com.frogobox.urlads.internal.engine.OpenGraphMetadataFetcher
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Renders all 10 Shopee UI variations and all 10 Play Store UI variations directly via Android
 * Views on the connected device (including real Shopee product photo, Play Store icon &
 * Indonesian description, and interstitial top chrome) and saves crisp PNG previews.
 */
@RunWith(AndroidJUnit4::class)
class AffiliateVariantPreviewCaptureTest {

    @Test
    fun renderAllTwentyAdVariantPreviews() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val outputDir = File(context.getExternalFilesDir(null), "previews").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        val shopeeItem = UrlAdItem(
            id = "shopee_preview_50471598414",
            url = "https://s.shopee.co.id/2BHPtm46t8",
            title = "hijab instan khiban two tone kombinasi// hijab kombinasi bandana two tone instan bahan jersey",
            ctaText = AffiliatePlatform.SHOPEE.defaultCtaText,
            clickUrl = "https://s.shopee.co.id/2BHPtm46t8",
            contentType = AdContentType.AFFILIATE_CARD,
            clickBehavior = ClickBehavior.CALLBACK_ONLY,
            affiliate = AffiliateMetadata(
                platform = AffiliatePlatform.SHOPEE,
                productId = "50471598414",
                price = "21,8RB",
                soldCount = "4RB+",
                shopName = "Lia_rismawanti",
                productPageUrl = "https://shopee.co.id/product/39832328/50471598414"
            )
        )

        val playStoreItem = UrlAdItem(
            id = "playstore_preview_beatpulsetile",
            url = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
            title = "Beat Pulse Tile: Piano Rhythm",
            ctaText = AffiliatePlatform.PLAY_STORE.defaultCtaText,
            clickUrl = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
            contentType = AdContentType.AFFILIATE_CARD,
            clickBehavior = ClickBehavior.CALLBACK_ONLY,
            affiliate = AffiliateMetadata(
                platform = AffiliatePlatform.PLAY_STORE,
                productId = "com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
                price = "Gratis",
                shopName = "Google Play"
            )
        )

        val config = UrlAdsConfig.Builder()
            .adSources(listOf(shopeeItem, playStoreItem))
            .allowedDomains(AffiliatePlatform.ALL_DOMAINS)
            .build()

        // Fetch real Shopee product photo + real Play Store icon & Indonesian description once
        val shopeeOg = OpenGraphMetadataFetcher.fetchBest(
            listOfNotNull(shopeeItem.affiliate?.productPageUrl, shopeeItem.url),
            config
        )
        val shopeeBitmap = shopeeOg?.imageUrl?.let { SafeImageLoader.loadBitmap(it, config) }
        assertNotNull("Expected Shopee product bitmap from OpenGraph", shopeeBitmap)

        val playOg = OpenGraphMetadataFetcher.fetchBest(listOf(playStoreItem.url), config)
        val playIconBitmap = playOg?.imageUrl?.let { SafeImageLoader.loadBitmap(it, config) }
        val playDesc = playOg?.description
            ?: "Ketuk, iris & tembak sesuai irama! Lawan bot, pelihara hewan peliharaan & mainkan secara offline"
        assertNotNull("Expected Play Store app icon bitmap from OpenGraph", playIconBitmap)

        val playShotBitmaps = playOg?.screenshotUrls.orEmpty().mapNotNull { shotUrl ->
            SafeImageLoader.loadBitmap(shotUrl, config)
        }
        assertEquals(true, playShotBitmaps.isNotEmpty())

        val widthPx = 1080
        val heightPx = 2400

        // Render all 10 Shopee variants
        val shopeePalette = AffiliateUiPrimitives.resolvePalette(context, AffiliatePlatform.SHOPEE)
        val shopeeData = AffiliateBindData(
            adItem = shopeeItem,
            platform = AffiliatePlatform.SHOPEE,
            palette = shopeePalette,
            destinationUrl = shopeeItem.url,
            initialTitle = shopeeItem.title,
            formattedPrice = AffiliateCardView.formatPrice(shopeeItem.affiliate?.price),
            soldText = shopeeItem.affiliate?.soldCount,
            shopText = shopeeItem.affiliate?.shopName,
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, AffiliatePlatform.SHOPEE.defaultCtaText),
            onCtaClicked = {}
        )

        ShopeeCardVariant.entries.forEachIndexed { index, variant ->
            val fileName = String.format(
                Locale.US,
                "shopee_%02d_%s.png",
                index + 1,
                variant.name.lowercase(Locale.US)
            )
            instrumentation.runOnMainSync {
                val root = buildStageRoot(context, shopeePalette, ambientBitmap = null)
                val contentLayer = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                root.addView(contentLayer)

                val handles = ShopeeVariantRenderer.render(context, contentLayer, variant, shopeeData)
                handles.placeholderView?.visibility = View.GONE
                handles.productImageView?.apply {
                    setImageBitmap(shopeeBitmap)
                    visibility = View.VISIBLE
                    alpha = 1f
                }
                handles.applyInsets(96, 48, 0, 0, false)
                addTopChromeOverlay(context, root, shopeeItem.title.orEmpty(), topInsetPx = 96)

                renderAndSave(root, widthPx, heightPx, File(outputDir, fileName))
            }
        }

        // Render all 10 Play Store variants
        val playPalette = AffiliateUiPrimitives.resolvePalette(context, AffiliatePlatform.PLAY_STORE)
        val playAmbient = playIconBitmap!!.scale(18, 18, filter = true)
        val playData = AffiliateBindData(
            adItem = playStoreItem,
            platform = AffiliatePlatform.PLAY_STORE,
            palette = playPalette,
            destinationUrl = playStoreItem.url,
            initialTitle = playStoreItem.title,
            formattedPrice = AffiliateCardView.formatPrice(playStoreItem.affiliate?.price),
            soldText = null,
            shopText = playStoreItem.affiliate?.shopName,
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, AffiliatePlatform.PLAY_STORE.defaultCtaText),
            onCtaClicked = {}
        )

        PlayStoreCardVariant.entries.forEachIndexed { index, variant ->
            val fileName = String.format(
                Locale.US,
                "playstore_%02d_%s.png",
                index + 1,
                variant.name.lowercase(Locale.US)
            )
            val screenshotBg = playShotBitmaps[index % playShotBitmaps.size]
            instrumentation.runOnMainSync {
                val root = buildStageRoot(
                    context = context,
                    palette = playPalette,
                    ambientBitmap = playAmbient,
                    screenshotBackdrop = screenshotBg
                )
                val contentLayer = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                root.addView(contentLayer)

                val handles = PlayStoreVariantRenderer.render(context, contentLayer, variant, playData)
                handles.placeholderView?.visibility = View.GONE
                handles.subtitleView?.apply {
                    text = playDesc
                    visibility = View.VISIBLE
                }
                handles.appIconImageView?.setImageBitmap(playIconBitmap)
                handles.iconRevealView?.apply {
                    visibility = View.VISIBLE
                    alpha = 1f
                    scaleX = 1f
                    scaleY = 1f
                }
                handles.applyInsets(96, 48, 0, 0, false)
                addTopChromeOverlay(context, root, playStoreItem.title.orEmpty(), topInsetPx = 96)

                renderAndSave(root, widthPx, heightPx, File(outputDir, fileName))
            }
        }

        playAmbient.recycle()
        playShotBitmaps.forEach { it.recycle() }
        shopeeBitmap?.recycle()
        playIconBitmap.recycle()

        val generated = outputDir.listFiles { f -> f.extension == "png" }?.size ?: 0
        assertEquals(ShopeeCardVariant.entries.size + PlayStoreCardVariant.entries.size, generated)
    }

    @Test
    fun renderSixSocialAndCreatorPlatformPreviews() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val outputDir = File(context.getExternalFilesDir(null), "previews_social").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        val config = UrlAdsConfig.Builder()
            .allowedDomains(AffiliatePlatform.ALL_DOMAINS)
            .build()

        val samples = listOf(
            Triple(
                "social_01_youtube_video.png",
                SocialCardVariant.SPOTLIGHT_CREATOR_HERO,
                UrlAdItem(
                    url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    affiliate = AffiliateMetadata(platform = AffiliatePlatform.YOUTUBE)
                )
            ),
            Triple(
                "social_02_youtube_channel.png",
                SocialCardVariant.FLOATING_CREATOR_CARD,
                UrlAdItem(
                    url = "https://www.youtube.com/@GoogleDevelopers",
                    ctaText = context.getString(R.string.urlads_social_youtube_channel_cta),
                    affiliate = AffiliateMetadata(platform = AffiliatePlatform.YOUTUBE)
                )
            ),
            Triple(
                "social_03_tiktok_account.png",
                SocialCardVariant.SPOTLIGHT_CREATOR_HERO,
                UrlAdItem(
                    url = "https://www.tiktok.com/@tiktok",
                    title = "TikTok Official",
                    affiliate = AffiliateMetadata(platform = AffiliatePlatform.TIKTOK_ACCOUNT)
                )
            ),
            Triple(
                "social_04_instagram_account.png",
                SocialCardVariant.FLOATING_CREATOR_CARD,
                UrlAdItem(
                    url = "https://www.instagram.com/instagram/",
                    title = "Instagram",
                    affiliate = AffiliateMetadata(platform = AffiliatePlatform.INSTAGRAM)
                )
            ),
            Triple(
                "social_05_x_account.png",
                SocialCardVariant.CREATOR_SHOWCASE_SHEET,
                UrlAdItem(
                    url = "https://x.com/android",
                    title = "Android",
                    affiliate = AffiliateMetadata(platform = AffiliatePlatform.X)
                )
            ),
            Triple(
                "social_06_lynkid.png",
                SocialCardVariant.CREATOR_SHOWCASE_SHEET,
                UrlAdItem(
                    url = "https://lynk.id/frogobox",
                    title = "FrogoBox Digital Store",
                    affiliate = AffiliateMetadata(platform = AffiliatePlatform.LYNK_ID, price = "Gratis")
                )
            )
        )

        samples.forEach { (fileName, variant, item) ->
            val platform = item.affiliate?.platform ?: AffiliatePlatform.detect(item.url)
            val palette = AffiliateUiPrimitives.resolvePalette(context, platform)
            val isYouTubeVideo = platform == AffiliatePlatform.YOUTUBE &&
                AffiliatePlatform.extractYouTubeVideoId(item.url) != null
            val og = OpenGraphMetadataFetcher.fetch(item.url, config)
            val bitmap = og?.imageUrl?.let { SafeImageLoader.loadBitmap(it, config) }
            val ambient = bitmap?.scale(18, 18, filter = true)

            val rawCta = item.ctaText ?: platform.defaultCtaText
            val bindData = AffiliateBindData(
                adItem = item,
                platform = platform,
                palette = palette,
                destinationUrl = item.url,
                initialTitle = item.title ?: og?.title,
                formattedPrice = AffiliateCardView.formatPrice(item.affiliate?.price),
                soldText = null,
                shopText = item.affiliate?.shopName,
                ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, rawCta),
                onCtaClicked = {}
            )

            instrumentation.runOnMainSync {
                val root = buildStageRoot(context, palette, ambientBitmap = ambient)
                val contentLayer = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                root.addView(contentLayer)

                val handles = SocialCreatorVariantRenderer.render(context, contentLayer, variant, bindData, item.url)
                handles.placeholderView?.visibility = View.GONE
                if (!og?.description.isNullOrBlank()) {
                    handles.subtitleView?.apply {
                        text = og.description
                        visibility = View.VISIBLE
                    }
                }
                if (bitmap != null) {
                    if (isYouTubeVideo) {
                        handles.productImageView?.setImageBitmap(bitmap)
                        handles.iconRevealView?.apply {
                            visibility = View.VISIBLE
                            alpha = 1f
                            scaleX = 1f
                            scaleY = 1f
                        }
                    } else {
                        handles.appIconImageView?.apply {
                            setImageBitmap(bitmap)
                            visibility = View.VISIBLE
                            alpha = 1f
                        }
                    }
                }
                handles.applyInsets(96, 48, 0, 0, false)
                addTopChromeOverlay(
                    context = context,
                    root = root,
                    title = bindData.initialTitle ?: platform.displayName,
                    topInsetPx = 96
                )
                renderAndSave(root, 1080, 2400, File(outputDir, fileName))
            }
            ambient?.recycle()
            bitmap?.recycle()
        }

        val generated = outputDir.listFiles { f -> f.extension == "png" }?.size ?: 0
        assertEquals(6, generated)
    }

    @Test
    fun renderAllSixPlayablePreviews() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val outputDir = File(context.getExternalFilesDir(null), "previews_playable").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        val config = UrlAdsConfig.Builder()
            .allowedDomains(AffiliatePlatform.ALL_DOMAINS)
            .build()

        // 1. Fetch real Shopee photo
        val shopeeItem = UrlAdItem(
            id = "shopee_play",
            url = "https://s.shopee.co.id/2BHPtm46t8",
            title = "hijab instan khiban two tone kombinasi// hijab kombinasi bandana two tone instan bahan jersey",
            ctaText = AffiliatePlatform.SHOPEE.defaultCtaText,
            clickUrl = "https://s.shopee.co.id/2BHPtm46t8",
            contentType = AdContentType.AFFILIATE_CARD,
            affiliate = AffiliateMetadata(
                platform = AffiliatePlatform.SHOPEE,
                price = "21,8RB",
                soldCount = "4RB+",
                shopName = "Lia_rismawanti",
                productPageUrl = "https://shopee.co.id/product/39832328/50471598414"
            )
        )
        val shopeeOg = OpenGraphMetadataFetcher.fetchBest(
            listOfNotNull(shopeeItem.affiliate?.productPageUrl, shopeeItem.url),
            config
        )
        val shopeeBmp = shopeeOg?.imageUrl?.let { SafeImageLoader.loadBitmap(it, config) }
        val shopeePalette = AffiliateUiPrimitives.resolvePalette(context, AffiliatePlatform.SHOPEE)
        val shopeeData = AffiliateBindData(
            adItem = shopeeItem,
            platform = AffiliatePlatform.SHOPEE,
            palette = shopeePalette,
            destinationUrl = shopeeItem.url,
            initialTitle = shopeeItem.title,
            formattedPrice = AffiliateCardView.formatPrice(shopeeItem.affiliate?.price),
            soldText = shopeeItem.affiliate?.soldCount,
            shopText = shopeeItem.affiliate?.shopName,
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, AffiliatePlatform.SHOPEE.defaultCtaText),
            onCtaClicked = {}
        )

        // Playable 1: Shopee Scratch Reveal (simulate realistic finger scratch across center)
        instrumentation.runOnMainSync {
            val root = buildStageRoot(context, shopeePalette, ambientBitmap = null)
            val content = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(content)
            val handles = ShopeeVariantRenderer.render(context, content, ShopeeCardVariant.PLAYABLE_SCRATCH_REVEAL, shopeeData)
            handles.placeholderView?.visibility = View.GONE
            handles.productImageView?.apply {
                setImageBitmap(shopeeBmp)
                visibility = View.VISIBLE
                alpha = 1f
            }
            handles.applyInsets(96, 48, 0, 0, false)
            addTopChromeOverlay(context, root, shopeeItem.title.orEmpty(), 96)

            val wSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY)
            root.measure(wSpec, hSpec)
            root.layout(0, 0, 1080, 2400)

            // Simulate a gentle S-stroke finger scratch across the foil to show live reveal
            findChildOfType(root, ScratchRevealOverlayView::class.java)?.let { scratch ->
                val now = SystemClock.uptimeMillis()
                val pts = listOf(
                    260f to 780f, 420f to 720f, 640f to 760f, 820f to 860f,
                    700f to 980f, 480f to 960f, 300f to 1040f, 540f to 1140f, 780f to 1160f
                )
                scratch.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, pts[0].first, pts[0].second, 0))
                pts.drop(1).forEachIndexed { idx, (x, y) ->
                    scratch.dispatchTouchEvent(MotionEvent.obtain(now, now + (idx + 1) * 16L, MotionEvent.ACTION_MOVE, x, y, 0))
                }
                val last = pts.last()
                scratch.dispatchTouchEvent(MotionEvent.obtain(now, now + 200L, MotionEvent.ACTION_UP, last.first, last.second, 0))
            }
            renderAlreadyLaidOut(root, 1080, 2400, File(outputDir, "playable_01_shopee_scratch.png"))
            handles.onRelease?.invoke()
        }

        // Playable 2: Shopee Mystery Gift Picker
        instrumentation.runOnMainSync {
            val root = buildStageRoot(context, shopeePalette, ambientBitmap = null)
            val content = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(content)
            val handles = ShopeeVariantRenderer.render(context, content, ShopeeCardVariant.PLAYABLE_GIFT_PICKER, shopeeData)
            handles.placeholderView?.visibility = View.GONE
            handles.productImageView?.apply {
                setImageBitmap(shopeeBmp)
                visibility = View.VISIBLE
                alpha = 1f
            }
            handles.applyInsets(96, 48, 0, 0, false)
            addTopChromeOverlay(context, root, shopeeItem.title.orEmpty(), 96)
            renderAndSave(root, 1080, 2400, File(outputDir, "playable_02_shopee_gift.png"))
            handles.onRelease?.invoke()
        }

        // 2. Fetch real Play Store icon + HD screenshots
        val playItem = UrlAdItem(
            id = "play_play",
            url = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
            title = "Beat Pulse Tile: Piano Rhythm",
            ctaText = AffiliatePlatform.PLAY_STORE.defaultCtaText,
            clickUrl = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
            contentType = AdContentType.AFFILIATE_CARD,
            affiliate = AffiliateMetadata(platform = AffiliatePlatform.PLAY_STORE, price = "Gratis")
        )
        val playOg = OpenGraphMetadataFetcher.fetchBest(listOf(playItem.url), config)
        val playIcon = playOg?.imageUrl?.let { SafeImageLoader.loadBitmap(it, config) }
        val playDesc = playOg?.description ?: "Ketuk, iris & tembak sesuai irama!"
        val playShots = playOg?.screenshotUrls.orEmpty().take(4).mapNotNull { SafeImageLoader.loadBitmap(it, config) }
        val playPalette = AffiliateUiPrimitives.resolvePalette(context, AffiliatePlatform.PLAY_STORE)
        val playData = AffiliateBindData(
            adItem = playItem,
            platform = AffiliatePlatform.PLAY_STORE,
            palette = playPalette,
            destinationUrl = playItem.url,
            initialTitle = playItem.title,
            formattedPrice = "Gratis",
            soldText = null,
            shopText = "Google Play",
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, AffiliatePlatform.PLAY_STORE.defaultCtaText),
            onCtaClicked = {}
        )

        // Playable 3: Play Store Tap Rhythm Arcade
        instrumentation.runOnMainSync {
            val root = buildStageRoot(context, playPalette, ambientBitmap = null, screenshotBackdrop = playShots.firstOrNull())
            val content = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(content)
            val handles = PlayStoreVariantRenderer.render(context, content, PlayStoreCardVariant.PLAYABLE_TAP_RHYTHM, playData)
            handles.placeholderView?.visibility = View.GONE
            handles.subtitleView?.apply { text = playDesc; visibility = View.VISIBLE }
            handles.appIconImageView?.setImageBitmap(playIcon)
            handles.iconRevealView?.apply { visibility = View.VISIBLE; alpha = 1f; scaleX = 1f; scaleY = 1f }
            handles.applyInsets(96, 48, 0, 0, false)
            addTopChromeOverlay(context, root, playItem.title.orEmpty(), 96)
            renderAndSave(root, 1080, 2400, File(outputDir, "playable_03_playstore_rhythm.png"))
            handles.onRelease?.invoke()
        }

        // Playable 4: Play Store Interactive Swipe Screenshot Deck
        instrumentation.runOnMainSync {
            val root = buildStageRoot(context, playPalette, ambientBitmap = null, screenshotBackdrop = playShots.getOrNull(1) ?: playShots.firstOrNull())
            val content = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(content)
            val handles = PlayStoreVariantRenderer.render(context, content, PlayStoreCardVariant.PLAYABLE_TRY_SLIDER, playData)
            handles.placeholderView?.visibility = View.GONE
            handles.subtitleView?.apply { text = playDesc; visibility = View.VISIBLE }
            handles.appIconImageView?.setImageBitmap(playIcon)
            handles.iconRevealView?.apply { visibility = View.VISIBLE; alpha = 1f; scaleX = 1f; scaleY = 1f }
            if (playShots.isNotEmpty()) {
                handles.onScreenshotsReady?.invoke(playShots)
                findChildOfType(root, InteractiveSwipeDeckView::class.java)?.apply {
                    visibility = View.VISIBLE
                    alpha = 1f
                }
            }
            handles.applyInsets(96, 48, 0, 0, false)
            addTopChromeOverlay(context, root, playItem.title.orEmpty(), 96)
            renderAndSave(root, 1080, 2400, File(outputDir, "playable_04_playstore_deck.png"))
            handles.onRelease?.invoke()
        }

        // 3. Social Playable 5 (YouTube Channel Like Burst with real avatar + 3 recent video thumbnails!)
        val ytChannelItem = UrlAdItem(
            url = "https://www.youtube.com/@GoogleDevelopers",
            ctaText = context.getString(R.string.urlads_social_youtube_channel_cta),
            affiliate = AffiliateMetadata(platform = AffiliatePlatform.YOUTUBE)
        )
        val ytChOg = OpenGraphMetadataFetcher.fetch(ytChannelItem.url, config)
        val ytChAvatar = (ytChOg?.avatarUrl ?: ytChOg?.imageUrl)?.let { SafeImageLoader.loadBitmap(it, config) }
        val ytChGallery = ytChOg?.screenshotUrls.orEmpty().take(3).mapNotNull { SafeImageLoader.loadBitmap(it, config) }
        val ytPalette = AffiliateUiPrimitives.resolvePalette(context, AffiliatePlatform.YOUTUBE)
        val ytChData = AffiliateBindData(
            adItem = ytChannelItem,
            platform = AffiliatePlatform.YOUTUBE,
            palette = ytPalette,
            destinationUrl = ytChannelItem.url,
            initialTitle = ytChOg?.title ?: "@GoogleDevelopers",
            formattedPrice = null,
            soldText = null,
            shopText = null,
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, ytChannelItem.ctaText!!),
            onCtaClicked = {}
        )

        instrumentation.runOnMainSync {
            val root = buildStageRoot(context, ytPalette, ambientBitmap = null, screenshotBackdrop = ytChGallery.firstOrNull())
            val content = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(content)
            val handles = SocialCreatorVariantRenderer.render(context, content, SocialCardVariant.PLAYABLE_LIKE_BURST, ytChData, ytChannelItem.url)
            if (!ytChOg?.description.isNullOrBlank()) {
                handles.subtitleView?.apply { text = ytChOg.description; visibility = View.VISIBLE }
            }
            if (ytChAvatar != null) {
                handles.appIconImageView?.apply { setImageBitmap(ytChAvatar); visibility = View.VISIBLE; alpha = 1f }
            }
            if (ytChGallery.isNotEmpty()) {
                handles.galleryImageViews.forEachIndexed { idx, img ->
                    ytChGallery.getOrNull(idx)?.let { img.setImageBitmap(it) }
                }
                handles.galleryContainer?.apply { visibility = View.VISIBLE; alpha = 1f }
            }
            handles.applyInsets(96, 48, 0, 0, false)
            addTopChromeOverlay(context, root, ytChData.initialTitle.orEmpty(), 96)

            val wSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY)
            root.measure(wSpec, hSpec)
            root.layout(0, 0, 1080, 2400)

            // Spawn 2 reaction bursts mid-air so hearts/sparks are visible in the preview
            findChildOfType(root, ReactionBurstCanvasView::class.java)?.let { burst ->
                val now = SystemClock.uptimeMillis()
                burst.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 360f, 820f, 0))
                burst.dispatchTouchEvent(MotionEvent.obtain(now, now + 10L, MotionEvent.ACTION_DOWN, 710f, 760f, 0))
                burst.dispatchTouchEvent(MotionEvent.obtain(now, now + 20L, MotionEvent.ACTION_DOWN, 540f, 640f, 0))
            }
            renderAlreadyLaidOut(root, 1080, 2400, File(outputDir, "playable_05_social_like_burst.png"))
            handles.onRelease?.invoke()
        }

        // 4. Social Playable 6 (YouTube Video Quiz/Poll Card with real 16:9 thumbnail + channel avatar + gallery!)
        val ytVidItem = UrlAdItem(
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            affiliate = AffiliateMetadata(platform = AffiliatePlatform.YOUTUBE)
        )
        val ytVidOg = OpenGraphMetadataFetcher.fetch(ytVidItem.url, config)
        val ytVidThumb = ytVidOg?.imageUrl?.let { SafeImageLoader.loadBitmap(it, config) }
        val ytVidAvatar = ytVidOg?.avatarUrl?.let { SafeImageLoader.loadBitmap(it, config) }
        val ytVidGallery = ytVidOg?.screenshotUrls.orEmpty().take(3).mapNotNull { SafeImageLoader.loadBitmap(it, config) }
        val ytVidAmbient = ytVidThumb?.scale(18, 18, filter = true)
        val ytVidData = AffiliateBindData(
            adItem = ytVidItem,
            platform = AffiliatePlatform.YOUTUBE,
            palette = ytPalette,
            destinationUrl = ytVidItem.url,
            initialTitle = ytVidOg?.title ?: "YouTube Video",
            formattedPrice = null,
            soldText = null,
            shopText = null,
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, AffiliatePlatform.YOUTUBE.defaultCtaText),
            onCtaClicked = {}
        )

        instrumentation.runOnMainSync {
            val root = buildStageRoot(context, ytPalette, ambientBitmap = ytVidAmbient)
            val content = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(content)
            val handles = SocialCreatorVariantRenderer.render(context, content, SocialCardVariant.PLAYABLE_QUIZ_POLL, ytVidData, ytVidItem.url)
            if (!ytVidOg?.authorName.isNullOrBlank()) {
                handles.authorView?.text = ytVidOg.authorName
            }
            if (!ytVidOg?.description.isNullOrBlank()) {
                handles.subtitleView?.apply { text = ytVidOg.description; visibility = View.VISIBLE }
            }
            if (ytVidThumb != null) {
                handles.productImageView?.setImageBitmap(ytVidThumb)
                handles.iconRevealView?.apply { visibility = View.VISIBLE; alpha = 1f; scaleX = 1f; scaleY = 1f }
            }
            if (ytVidAvatar != null) {
                handles.appIconImageView?.apply { setImageBitmap(ytVidAvatar); visibility = View.VISIBLE; alpha = 1f }
            }
            if (ytVidGallery.isNotEmpty()) {
                handles.galleryImageViews.forEachIndexed { idx, img ->
                    ytVidGallery.getOrNull(idx)?.let { img.setImageBitmap(it) }
                }
                handles.galleryContainer?.apply { visibility = View.VISIBLE; alpha = 1f }
            }
            handles.applyInsets(96, 48, 0, 0, false)
            addTopChromeOverlay(context, root, ytVidData.initialTitle.orEmpty(), 96)
            renderAndSave(root, 1080, 2400, File(outputDir, "playable_06_social_quiz_poll.png"))
            handles.onRelease?.invoke()
        }

        shopeeBmp?.recycle()
        playIcon?.recycle()
        playShots.forEach { it.recycle() }
        ytChAvatar?.recycle()
        ytChGallery.forEach { it.recycle() }
        ytVidThumb?.recycle()
        ytVidAvatar?.recycle()
        ytVidGallery.forEach { it.recycle() }
        ytVidAmbient?.recycle()

        val generated = outputDir.listFiles { f -> f.extension == "png" }?.size ?: 0
        assertEquals(6, generated)
    }

    private fun <T : View> findChildOfType(root: View, clazz: Class<T>): T? {
        if (clazz.isInstance(root)) return clazz.cast(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findChildOfType(root.getChildAt(i), clazz)
                if (found != null) return found
            }
        }
        return null
    }

    private fun renderAlreadyLaidOut(view: View, widthPx: Int, heightPx: Int, outFile: File) {
        val fullBitmap = createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fullBitmap)
        view.draw(canvas)

        val scaled = fullBitmap.scale(540, 1200, filter = true)
        fullBitmap.recycle()

        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        scaled.recycle()
    }

    private fun buildStageRoot(
        context: Context,
        palette: PlatformPalette,
        ambientBitmap: Bitmap?,
        screenshotBackdrop: Bitmap? = null
    ): FrameLayout {
        val backdropColor = ContextCompat.getColor(context, R.color.urlads_backdrop_canvas)
        val root = FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(palette.heroStartColor, palette.heroEndColor)
            )
        }
        if (screenshotBackdrop != null) {
            root.addView(
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(screenshotBackdrop)
                    alpha = 1f
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
            )
            root.addView(
                View(context).apply {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(
                            0x590B0D12,
                            0x730B0D12,
                            0xCC0B0D12.toInt(),
                            0xF20B0D12.toInt()
                        )
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
            )
        } else if (ambientBitmap != null) {
            root.addView(
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(ambientBitmap)
                    alpha = 0.65f
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
            )
            root.addView(
                View(context).apply {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(
                            ContextCompat.getColor(context, R.color.urlads_ambient_tint),
                            backdropColor
                        )
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
            )
        }
        return root
    }

    private fun addTopChromeOverlay(
        context: Context,
        root: FrameLayout,
        title: String,
        topInsetPx: Int
    ) {
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }

        // Top protective scrim
        root.addView(
            View(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        ContextCompat.getColor(context, R.color.urlads_scrim_top_start),
                        ContextCompat.getColor(context, R.color.urlads_scrim_top_mid),
                        ContextCompat.getColor(context, R.color.urlads_scrim_transparent)
                    )
                )
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    topInsetPx + dp(72f),
                    Gravity.TOP
                )
            }
        )

        val bar = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                topMargin = topInsetPx + dp(12f)
                leftMargin = dp(12f)
                rightMargin = dp(12f)
            }
        }

        val startGroup = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.START or Gravity.CENTER_VERTICAL
            )
        }
        startGroup.addView(
            TextView(context).apply {
                text = context.getString(R.string.urlads_badge_label)
                setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                gravity = Gravity.CENTER
                minHeight = dp(24f)
                setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(6f).toFloat()
                    setColor(ContextCompat.getColor(context, R.color.urlads_pill_surface))
                    setStroke(dp(1f), ContextCompat.getColor(context, R.color.urlads_pill_border))
                }
            }
        )
        startGroup.addView(
            TextView(context).apply {
                text = title
                setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dp(176f)
                minHeight = dp(24f)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(6f).toFloat()
                    setColor(ContextCompat.getColor(context, R.color.urlads_pill_surface))
                    setStroke(dp(1f), ContextCompat.getColor(context, R.color.urlads_pill_border))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6f) }
            }
        )
        bar.addView(startGroup)

        // Close X button
        val closeView = CountdownCloseView(context).apply {
            updateCountdown(0L, 0L)
            layoutParams = FrameLayout.LayoutParams(
                dp(48f),
                dp(48f),
                Gravity.END or Gravity.CENTER_VERTICAL
            )
        }
        bar.addView(closeView)
        root.addView(bar)
    }

    private fun renderAndSave(view: View, widthPx: Int, heightPx: Int, outFile: File) {
        val widthSpec = View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        view.measure(widthSpec, heightSpec)
        view.layout(0, 0, widthPx, heightPx)

        val fullBitmap = createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fullBitmap)
        view.draw(canvas)

        val scaled = fullBitmap.scale(540, 1200, filter = true)
        fullBitmap.recycle()

        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        scaled.recycle()
    }
}
