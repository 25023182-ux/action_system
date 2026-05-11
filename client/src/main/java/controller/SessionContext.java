package controller;

import model.UserModel;

/** Holds the currently logged-in user for the lifetime of the session. */
public final class SessionContext {

    private static UserModel currentUser;

    private SessionContext() {
    }

    public static UserModel getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentUser(UserModel user) {
        currentUser = user;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static boolean hasRole(String role) {
        return currentUser != null && currentUser.hasRole(role);
    }

    public static void clear() {
        currentUser = null;
    }
}
