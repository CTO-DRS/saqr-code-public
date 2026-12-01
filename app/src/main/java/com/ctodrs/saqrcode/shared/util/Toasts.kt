package com.ctodrs.saqrcode.shared.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal fun toast(ctx: android.content.Context, res: Int) =
    android.widget.Toast.makeText(ctx, res, android.widget.Toast.LENGTH_SHORT).show()
