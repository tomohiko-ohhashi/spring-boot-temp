package com.example.app.auth;

import java.util.List;

/**
 * Sessions were ended on purpose: logout, "log out other devices", a password change or reset, or
 * an admin action. Not sent when a session simply times out. Features that tie something to a
 * device (such as Web Push) listen to forget it.
 *
 * @param handles the ended sessions, named as {@link DeviceSessions#handle} names them
 */
public record SessionsEndedEvent(List<String> handles) {}
