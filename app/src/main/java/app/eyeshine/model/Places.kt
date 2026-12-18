package app.eyeshine.model

import android.content.Context
import app.eyeshine.R

object Places {
    fun spots(context: Context): List<String> = context.resources.getStringArray(R.array.spots).toList()

    fun plugSuspects(context: Context): List<String> = context.resources.getStringArray(R.array.plug_suspects).toList()
}
