package com.sect.mobile.shared.di

import android.content.Context
import com.sect.mobile.shared.cache.TokenCache

actual fun createTokenCache(): TokenCache = TokenCache(androidContext())