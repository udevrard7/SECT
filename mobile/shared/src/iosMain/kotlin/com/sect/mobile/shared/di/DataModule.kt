package com.sect.mobile.shared.di

import com.sect.mobile.shared.cache.TokenCache

actual fun createTokenCache(): TokenCache = TokenCache()