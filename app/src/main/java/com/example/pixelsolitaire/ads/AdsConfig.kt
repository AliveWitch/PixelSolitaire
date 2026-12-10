package com.example.pixelsolitaire.ads

import com.example.pixelsolitaire.BuildConfig

// Настройки рекламы, которые различаются для debug и release.
object AdsConfig {

    // Идентификатор блока межстраничной рекламы Яндекса.
    val interstitialAdUnitId: String = BuildConfig.YANDEX_INTERSTITIAL_AD_UNIT_ID

    // Идентификатор блока рекламы за вознаграждение.
    val rewardedAdUnitId: String = BuildConfig.YANDEX_REWARDED_AD_UNIT_ID

    // Реклама показывается не чаще одного раза на столько новых партий.
    const val GAMES_BETWEEN_INTERSTITIALS = 3
}
