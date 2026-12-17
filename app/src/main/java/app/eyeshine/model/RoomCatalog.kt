package app.eyeshine.model

import android.content.Context
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import app.eyeshine.R

/** Each room type comes with its own hiding spots and its own plug-in suspects. */
object RoomCatalog {
    @StringRes
    fun title(room: RoomType): Int = when (room) {
        RoomType.HOTEL -> R.string.room_hotel
        RoomType.HOSTEL_PG -> R.string.room_hostel
        RoomType.TRIAL_ROOM -> R.string.room_trial
        RoomType.WASHROOM -> R.string.room_washroom
    }

    @ArrayRes
    private fun spotsRes(room: RoomType): Int = when (room) {
        RoomType.HOTEL -> R.array.spots_hotel
        RoomType.HOSTEL_PG -> R.array.spots_hostel
        RoomType.TRIAL_ROOM -> R.array.spots_trial
        RoomType.WASHROOM -> R.array.spots_washroom
    }

    @ArrayRes
    private fun plugRes(room: RoomType): Int = when (room) {
        RoomType.HOTEL -> R.array.plug_hotel
        RoomType.HOSTEL_PG -> R.array.plug_hostel
        RoomType.TRIAL_ROOM -> R.array.plug_trial
        RoomType.WASHROOM -> R.array.plug_washroom
    }

    fun spots(context: Context, room: RoomType): List<String> = context.resources.getStringArray(spotsRes(room)).toList()

    fun plugSuspects(context: Context, room: RoomType): List<String> = context.resources.getStringArray(plugRes(room)).toList()
}
