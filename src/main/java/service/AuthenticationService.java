package service;

import database.DatabaseManager;
import model.User;
import util.AuthenticationException;
import util.DatabaseException;
import util.PasswordHasher;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Handles user registration, credential validation, password hashing, and active session state.
 */
public class AuthenticationService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,28}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final DatabaseManager databaseManager;
    private User currentUser;

    public AuthenticationService(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public User register(String username, String fullName, String email, String password,
                         String preferredStyle, String favoriteColor)
            throws AuthenticationException, DatabaseException {
        String cleanUser = username == null ? "" : username.trim();
        String cleanName = fullName == null ? "" : fullName.trim();
        String cleanEmail = email == null ? "" : email.trim();

        if (!USERNAME_PATTERN.matcher(cleanUser).matches()) {
            throw new AuthenticationException("Username must be 3-28 characters (letters, digits, or underscore).");
        }
        if (cleanName.length() < 2) {
            throw new AuthenticationException("Please enter your full name.");
        }
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            throw new AuthenticationException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new AuthenticationException("Password must be at least 6 characters long.");
        }

        if (databaseManager.findUserByUsernameOrEmail(cleanUser).isPresent()) {
            throw new AuthenticationException("Username '" + cleanUser + "' is already taken.");
        }
        if (databaseManager.findUserByUsernameOrEmail(cleanEmail).isPresent()) {
            throw new AuthenticationException("An account with email '" + cleanEmail + "' already exists.");
        }

        User user = new User(
                0,
                cleanUser,
                cleanName,
                cleanEmail,
                PasswordHasher.hash(password),
                preferredStyle != null && !preferredStyle.isBlank() ? preferredStyle : "Casual",
                favoriteColor != null && !favoriteColor.isBlank() ? favoriteColor : "Navy",
                LocalDateTime.now().toString()
        );
        User saved = databaseManager.createUser(user);
        this.currentUser = saved;
        return saved;
    }

    public User login(String usernameOrEmail, String password)
            throws AuthenticationException, DatabaseException {
        String identifier = usernameOrEmail == null ? "" : usernameOrEmail.trim();
        if (identifier.isEmpty() || password == null || password.isEmpty()) {
            throw new AuthenticationException("Please enter both username/email and password.");
        }

        Optional<User> found = databaseManager.findUserByUsernameOrEmail(identifier);
        if (found.isEmpty() || !PasswordHasher.verify(password, found.get().getPasswordHash())) {
            throw new AuthenticationException("Invalid username/email or password.");
        }

        this.currentUser = found.get();
        return this.currentUser;
    }

    public void updateProfilePreferences(String preferredStyle, String favoriteColor) throws DatabaseException {
        if (currentUser == null) {
            return;
        }
        databaseManager.updateUserPreferences(currentUser.getId(), preferredStyle, favoriteColor);
        currentUser.setPreferredStyle(preferredStyle);
        currentUser.setFavoriteColor(favoriteColor);
    }

    public void logout() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }
}
