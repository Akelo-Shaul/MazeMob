package com.shaulakelo.mazemob.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.shaulakelo.mazemob.BuildConfig

class InterstitialAdManager(private val context: Context) {

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false

    fun loadAd() {
        if (isLoading || interstitialAd != null) return
        isLoading = true

        InterstitialAd.load(
            context,
            BuildConfig.INTERSTITIAL_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoading = false
                }
            }
        )
    }

    fun showIfReady(activity: Activity, onComplete: () -> Unit) {
        // ── TESTING TOGGLE ───────────────────────────────────────────────
        // UNCOMMENT the next line to DISABLE ads (skip straight to gameplay).
        // COMMENT it again after testing to re-enable ads.
        // onComplete(); return

        val ad = interstitialAd
        if (ad == null) {
            loadAd()
            onComplete()
            return
        }

        interstitialAd = null
        ad?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadAd()
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadAd()
                onComplete()
            }
        }
        ad?.show(activity)
    }
}
