package io.github.hawawaiee.simplegallery.infra

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 모든 모듈이 함께 쓰는 횡단 관심사의 진입점.
 *
 * 어떤 스레드에서 일할지, 앱 수명의 작업을 어디에 둘지, 오류를 어떻게 남길지를 여기서만 정한다.
 */
public class Infra(
    public val log: Logger = AndroidLogger,
    /** 디스크와 ContentResolver 작업용. */
    public val io: CoroutineDispatcher = Dispatchers.IO,
    /** 큰 목록을 거르고 모으는 계산용. */
    public val compute: CoroutineDispatcher = Dispatchers.Default,
    main: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    /** 화면보다 오래 살아야 하는 작업(저장, 라이브러리 감시)의 스코프. 한 작업의 실패가 다른 작업을 멈추지 않는다. */
    public val appScope: CoroutineScope = CoroutineScope(
        SupervisorJob() + main + CoroutineExceptionHandler { _, e -> log.error("appScope", "처리되지 않은 오류", e) },
    )
}

public fun interface Logger {
    public fun error(tag: String, message: String, cause: Throwable?)
}

private object AndroidLogger : Logger {
    override fun error(tag: String, message: String, cause: Throwable?) {
        Log.e("SimpleGallery/$tag", message, cause)
    }
}
