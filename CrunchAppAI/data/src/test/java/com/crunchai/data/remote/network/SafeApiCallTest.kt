package com.crunchai.data.remote.network
import com.crunchai.data.remote.interceptor.NoConnectivityException
import com.example.crunchai.domain.common.DomainError
import com.example.crunchai.domain.common.DomainResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class SafeApiCallTest {
    @Test
    fun `успешный ответ возвращается без изменений`() =
        runBlocking {
            assertEquals(DomainResult.Success("ok"), safeApiCall { "ok" })
        }

    @Test
    fun `отсутствие сети преобразуется в Offline`() =
        runBlocking {
            val result = safeApiCall<String> { throw NoConnectivityException() }
            assertEquals(DomainResult.Failure(DomainError.Offline), result)
        }

    @Test
    fun `сетевой IOException преобразуется в Offline`() =
        runBlocking {
            val result = safeApiCall<String> { throw IOException("connection reset") }
            assertEquals(DomainResult.Failure(DomainError.Offline), result)
        }

    @Test
    fun `ошибка 5xx получает понятное сообщение`() =
        runBlocking {
            val result = safeApiCall<String> { throw httpError(503) }
            val error = (result as DomainResult.Failure).error
            assertEquals(
                DomainError.Server("Сервер временно недоступен (ошибка 503). Нажмите «Повторить»."),
                error,
            )
        }

    @Test
    fun `ошибка ИИ 502 распознаётся отдельно`() =
        runBlocking {
            val result = safeApiCall<String> { throw httpError(502) }
            assertEquals(DomainResult.Failure(DomainError.AiUnavailable), result)
        }

    @Test
    fun `неожиданная ошибка преобразуется в Unknown`() =
        runBlocking {
            val exception = IllegalStateException("bad response")
            val result = safeApiCall<String> { throw exception }
            assertEquals(DomainError.Unknown(exception), (result as DomainResult.Failure).error)
        }

    @Test
    fun `отмена корутины не превращается в сетевую ошибку`() {
        assertThrows(CancellationException::class.java) {
            runBlocking { safeApiCall<String> { throw CancellationException("cancelled") } }
        }
    }

    private fun httpError(code: Int): HttpException =
        HttpException(
            Response.error<Any>(
                code,
                "".toResponseBody("application/json".toMediaType()),
            ),
        )
}
