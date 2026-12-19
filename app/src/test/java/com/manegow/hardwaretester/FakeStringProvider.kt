package com.manegow.hardwaretester

import com.manegow.hardwaretester.di.StringProvider

internal class FakeStringProvider : StringProvider {
    override fun getString(resId: Int, vararg args: Any): String =
        if (args.isEmpty()) "res:$resId" else "res:$resId:${args.joinToString(",")}"
}