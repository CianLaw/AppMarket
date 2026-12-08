package com.app.market.domain.model.error

/**
 * 数据层抛给界面的可翻译失败原因。
 *
 * 数据层不写死任何语言的文案：只给 [code]，由界面用它去查自己的字符串资源，
 * 这样中英文都能落在各自的 strings 里。[message] 只用于日志排查，不直接展示。
 */
enum class AppFailureCode {
    RATE_LIMIT,
    NO_RELEASE,
    NETWORK,
    BAD_RESPONSE,
    NOT_CONFIGURED,
    UNKNOWN,
}

class AppFailure(
    val code: AppFailureCode,
    override val message: String = code.name,
    cause: Throwable? = null,
) : Exception(message, cause)
