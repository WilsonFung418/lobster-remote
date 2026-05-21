package com.lobsterremote.model

import com.google.gson.annotations.SerializedName

/**
 * Command model received from OpenClaw gateway
 */
sealed class RemoteCommand {
    abstract val id: String?

    data class OpenApp(
        @SerializedName("action") val action: String = "open_app",
        @SerializedName("package") val packageName: String,
        override val id: String? = null
    ) : RemoteCommand()

    data class Tap(
        @SerializedName("action") val action: String = "tap",
        @SerializedName("x") val x: Int,
        @SerializedName("y") val y: Int,
        override val id: String? = null
    ) : RemoteCommand()

    data class Type(
        @SerializedName("action") val action: String = "type",
        @SerializedName("text") val text: String,
        override val id: String? = null
    ) : RemoteCommand()

    data class Scroll(
        @SerializedName("action") val action: String = "scroll",
        @SerializedName("direction") val direction: String,
        override val id: String? = null
    ) : RemoteCommand()

    data class Screenshot(
        @SerializedName("action") val action: String = "screenshot",
        override val id: String? = null
    ) : RemoteCommand()

    data class SendNotification(
        @SerializedName("action") val action: String = "notification",
        @SerializedName("title") val title: String,
        @SerializedName("text") val text: String,
        override val id: String? = null
    ) : RemoteCommand()

    data class Dial(
        @SerializedName("action") val action: String = "dial",
        @SerializedName("number") val number: String,
        override val id: String? = null
    ) : RemoteCommand()

    data class Unknown(
        @SerializedName("action") val action: String,
        override val id: String? = null
    ) : RemoteCommand()
}

/**
 * Raw command from JSON (for parsing)
 */
data class RawCommand(
    val action: String,
    val id: String? = null,
    val package_name: String? = null,
    val x: Int? = null,
    val y: Int? = null,
    val text: String? = null,
    val direction: String? = null,
    val title: String? = null,
    val number: String? = null
) {
    fun toRemoteCommand(): RemoteCommand = when (action) {
        "open_app" -> RemoteCommand.OpenApp(packageName = package_name ?: "", id = id)
        "tap" -> RemoteCommand.Tap(x = x ?: 0, y = y ?: 0, id = id)
        "type" -> RemoteCommand.Type(text = text ?: "", id = id)
        "scroll" -> RemoteCommand.Scroll(direction = direction ?: "down", id = id)
        "screenshot" -> RemoteCommand.Screenshot(id = id)
        "notification" -> RemoteCommand.SendNotification(title = title ?: "", text = text ?: "", id = id)
        "dial" -> RemoteCommand.Dial(number = number ?: "", id = id)
        else -> RemoteCommand.Unknown(action = action, id = id)
    }
}

/**
 * Command result to send back
 */
data class CommandResult(
    val id: String?,
    val success: Boolean,
    val error: String? = null,
    val data: Any? = null
)