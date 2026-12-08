package com.app.market.ui.util

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** 当前时间戳（毫秒）。收藏/浏览记录只需要一个排序用的时间点。 */
@OptIn(ExperimentalTime::class)
fun nowEpochMillis(): Long = Clock.System.now().toEpochMilliseconds()
