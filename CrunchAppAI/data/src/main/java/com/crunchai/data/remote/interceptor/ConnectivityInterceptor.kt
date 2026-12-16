package com.crunchai.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject

class NoConnectivityException : IOException("Отсутствует подключение к интернету")

class ConnectivityInterceptor
    @Inject
    constructor() : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            // Пропускаем запрос в сеть напрямую, избавляясь от ложных срабатываний on emulators/ngrok
            return chain.proceed(chain.request())
        }
    }
