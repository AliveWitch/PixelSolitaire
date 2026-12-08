package com.example.pixelsolitaire.ads

import android.app.Activity
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.interstitial.InterstitialAd
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader

// Загружает межстраничную рекламу и показывает её между партиями.
class InterstitialAdController(private val activity: Activity) {

    private var adLoader: InterstitialAdLoader? = null
    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var gamesSinceLastAd = 0
    private var isDestroyed = false

    // Заранее загружает объявление, чтобы показ не задерживал игрока.
    fun preload() {
        val adUnitId = AdsConfig.interstitialAdUnitId
        if (isDestroyed || adUnitId.isBlank() || isLoading || interstitialAd != null) return

        val loader = adLoader ?: InterstitialAdLoader(activity).also { adLoader = it }
        val request = AdRequest.Builder(adUnitId).build()

        isLoading = true
        loader.loadAd(request, object : InterstitialAdLoadListener {
            override fun onAdLoaded(interstitialAd: InterstitialAd) {
                isLoading = false

                if (isDestroyed) {
                    interstitialAd.setAdEventListener(null)
                    return
                }
                this@InterstitialAdController.interstitialAd = interstitialAd
            }

            override fun onAdFailedToLoad(error: AdRequestError) {
                // Повторная загрузка произойдёт при следующей новой партии.
                isLoading = false
            }
        })
    }

    // Показывает рекламу в паузе между партиями или сразу продолжает игру.
    fun showBetweenGames(onFinished: () -> Unit) {
        if (isDestroyed) {
            onFinished()
            return
        }

        gamesSinceLastAd++
        val ad = interstitialAd

        if (ad == null || gamesSinceLastAd < AdsConfig.GAMES_BETWEEN_INTERSTITIALS) {
            preload()
            onFinished()
            return
        }

        // Счётчик сбрасывается только после фактического показа.
        interstitialAd = null
        gamesSinceLastAd = 0

        var isCompleted = false

        // Освобождает объявление и продолжает действие ровно один раз.
        fun complete() {
            if (isCompleted) return
            isCompleted = true

            ad.setAdEventListener(null)
            preload()
            onFinished()
        }

        ad.setAdEventListener(object : InterstitialAdEventListener {
            override fun onAdShown() = Unit
            override fun onAdFailedToShow(adError: AdError) = complete()
            override fun onAdDismissed() = complete()
            override fun onAdClicked() = Unit
            override fun onAdImpression(impressionData: ImpressionData?) = Unit
        })

        runCatching { ad.show(activity) }.onFailure { complete() }
    }

    // Освобождает ресурсы при закрытии игрового экрана.
    fun destroy() {
        isDestroyed = true
        interstitialAd?.setAdEventListener(null)
        interstitialAd = null
        adLoader = null
        isLoading = false
    }
}
