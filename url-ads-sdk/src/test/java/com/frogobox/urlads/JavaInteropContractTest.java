package com.frogobox.urlads;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import androidx.annotation.NonNull;
import com.frogobox.urlads.api.SimpleUrlInterstitialListener;
import com.frogobox.urlads.api.UrlAdsSdk;
import com.frogobox.urlads.api.UrlInterstitialLoadCallback;
import com.frogobox.urlads.api.UrlInterstitialShowCallback;
import com.frogobox.urlads.model.AdContentType;
import com.frogobox.urlads.model.ClickBehavior;
import com.frogobox.urlads.model.RotationStrategy;
import com.frogobox.urlads.model.UrlAdError;
import com.frogobox.urlads.model.UrlAdErrorCode;
import com.frogobox.urlads.model.UrlAdItem;
import com.frogobox.urlads.model.UrlAdsConfig;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import org.junit.Test;

/**
 * Verifies Java interoperability of the public SDK API surface.
 */
public class JavaInteropContractTest {

    @Test
    public void javaCallersCanBuildItemsConfigAndListeners() {
        UrlAdItem item = new UrlAdItem.Builder("https://promo.example.com/app")
            .id("java-promo-1")
            .title("Try App B")
            .ctaText("Install")
            .clickUrl("https://play.google.com/store/apps/details?id=com.example.appb")
            .durationSeconds(10)
            .weight(3)
            .contentType(AdContentType.AUTO)
            .clickBehavior(ClickBehavior.EXTERNAL_BROWSER)
            .build();

        assertEquals("java-promo-1", item.getId());
        assertEquals(Integer.valueOf(5), item.getDurationSeconds());
        assertEquals(3, item.getWeight());

        UrlAdItem fromUrl = UrlAdItem.fromUrl("https://cdn.example.com/banner.png");
        assertNotNull(fromUrl.getId());

        UrlAdsConfig config = new UrlAdsConfig.Builder()
            .adSources(Collections.singletonList(item))
            .urls(Arrays.asList("https://promo.example.com/b"))
            .rotationStrategy(RotationStrategy.WEIGHTED)
            .defaultCloseDelaySeconds(4)
            .loadTimeoutMillis(8000L)
            .maxFallbackAttempts(2)
            .cooldownSeconds(30)
            .maxImpressionsPerSession(5)
            .allowHttp(false)
            .clickBehavior(ClickBehavior.IN_APP_WEBVIEW)
            .allowedDomains(new HashSet<>(Arrays.asList("example.com", "play.google.com")))
            .blockedDomains(new HashSet<>(Collections.singletonList("bad.example.com")))
            .enableDebugLogging(false)
            .build();

        assertEquals(2, config.getAdSources().size());
        assertEquals(4, config.getDefaultCloseDelaySeconds());
        assertFalse(config.getAllowHttp());
        assertEquals(ClickBehavior.IN_APP_WEBVIEW, config.getClickBehavior());

        SimpleUrlInterstitialListener listener = new SimpleUrlInterstitialListener() {
            @Override
            public void onAdLoaded(@NonNull UrlAdItem adItem) {
                assertNotNull(adItem);
            }
        };
        UrlInterstitialLoadCallback loadCallback = listener;
        UrlInterstitialShowCallback showCallback = listener;
        assertNotNull(loadCallback);
        assertNotNull(showCallback);

        UrlAdError error = new UrlAdError(UrlAdErrorCode.AD_NOT_READY, "Not ready");
        assertEquals(UrlAdErrorCode.AD_NOT_READY, error.getCode());

        // Verify @JvmStatic method visibility
        assertFalse(UrlAdsSdk.isInitialized());
    }
}
