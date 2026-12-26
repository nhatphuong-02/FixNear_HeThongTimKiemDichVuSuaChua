package com.example.fixnear.core.push

enum class PushDestination {
    SignIn,
    WrongAccount,
    List,
    Detail,
}

object PushRoutePolicy {
    fun destination(currentUser: Int, recipient: Int, notification: Int): PushDestination =
        when {
            currentUser <= 0 -> PushDestination.SignIn
            recipient > 0 && recipient != currentUser -> PushDestination.WrongAccount
            notification <= 0 -> PushDestination.List
            else -> PushDestination.Detail
        }
}
