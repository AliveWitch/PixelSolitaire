package com.example.pixelsolitaire.ads

import android.app.Activity
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.rewarded.Reward
import com.yandex.mobile.ads.rewarded.RewardedAd
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoader

// Загружает рекламу за вознаграждение и выдаёт награду после полного просмотра.
class RewardedAdController(private val activity: Activity) {

    private var adLoader: RewardedAdLoader? = null
    private var rewardedAd: RewardedAd? = null
    private var isLoading = false
    private var isDestroyed = false

    // Заранее загружает объявление, чтобы показ не задерживал игрока.
    fun preload() {
        val adUnitId = AdsConfig.rewardedAdUnitId
        if (isDestroyed || adUnitId.isBlank() || isLoading || rewardedAd != null) return

        val loader = adLoader ?: RewardedAdLoader(activity).also { adLoader = it }
        val request = AdRequest.Builder(adUnitId).build()

        isLoading = true
        loader.loadAd(request, object : RewardedAdLoadListener {
            override fun onAdLoaded(rewarded: RewardedAd) {
                isLoading = false

                if (isDestroyed) {
                    rewarded.setAdEventListener(null)
                    return
                }
                this@RewardedAdController.rewardedAd = rewarded
            }

            override fun onAdFailedToLoad(error: AdRequestError) {
                // Повторная загрузка произойдёт при следующем запросе подсказки.
                isLoading = false
            }
        })
    }

    // Показывает рекламу. Результат true — награду можно выдать (в том числе если реклама недоступна).
    fun show(onResult: (Boolean) -> Unit) {
        if (isDestroyed) {
            onResult(true)
            return
        }

        val ad = rewardedAd
        if (ad == null) {
            preload()
            onResult(true)
            return
        }

        rewardedAd = null
        var isCompleted = false
        var isRewarded = false

        // Завершает показ ровно один раз и сообщает, можно ли выдать награду.
        fun complete(granted: Boolean) {
            if (isCompleted) return
            isCompleted = true

            ad.setAdEventListener(null)
            preload()
            onResult(granted || isRewarded)
        }

        ad.setAdEventListener(object : RewardedAdEventListener {
            override fun onAdShown() = Unit
            // Рекламу не удалось показать — действие продолжается без награды.
            override fun onAdFailedToShow(adError: AdError) = complete(granted = true)
            override fun onAdDismissed() = complete(granted = false)
            override fun onAdClicked() = Unit
            override fun onAdImpression(impressionData: ImpressionData?) = Unit
            override fun onRewarded(reward: Reward) {
                isRewarded = true
            }
        })

        runCatching { ad.show(activity) }.onFailure { complete(granted = true) }
    }

    // Освобождает ресурсы при закрытии игрового экрана.
    fun destroy() {
        isDestroyed = true
        rewardedAd?.setAdEventListener(null)
        rewardedAd = null
        adLoader = null
        isLoading = false
    }
}
