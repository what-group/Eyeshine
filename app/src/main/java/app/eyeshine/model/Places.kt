package app.eyeshine.model

import android.content.Context
import app.eyeshine.R

object Places {
    fun spots(context: Context): List<String> = context.resources.getStringArray(R.array.spots).toList()

    /** The same places in a word or two, for labels on the camera picture. In the same order as [spots]. */
    fun shortSpots(context: Context): List<String> = context.resources.getStringArray(R.array.spots_short).toList()

    /** Cameras in plain sight, and things that have one, for labels on the camera picture. */
    fun cameras(context: Context): List<String> = context.resources.getStringArray(R.array.cameras_short).toList()

    fun plugSuspects(context: Context): List<String> = context.resources.getStringArray(R.array.plug_suspects).toList()
}
