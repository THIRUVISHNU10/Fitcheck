package database;

import model.Clothing;
import model.Dress;
import model.Jacket;
import model.Outfit;
import model.OutfitRecommendation;
import model.SavedOutfit;
import model.Shirt;
import model.TShirt;
import model.Trousers;
import model.User;
import util.AppConfig;
import util.DatabaseException;
import util.PasswordHasher;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SQLite JDBC manager handling schema creation, seeding, and CRUD persistence across all modules.
 */
public class DatabaseManager {
    private final String jdbcUrl;
    private boolean initialized;

    public DatabaseManager() {
        this(AppConfig.getInstance().getDatabasePath());
    }

    public DatabaseManager(String dbFilePath) {
        Path path = Paths.get(dbFilePath).toAbsolutePath();
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
        } catch (Exception ignored) {
            // Connection step will raise a clean DatabaseException if directory creation failed.
        }
        this.jdbcUrl = "jdbc:sqlite:" + path;
    }

    public synchronized void initialize() throws DatabaseException {
        if (initialized) {
            return;
        }
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE,
                        full_name TEXT NOT NULL,
                        email TEXT NOT NULL UNIQUE,
                        password_hash TEXT NOT NULL,
                        preferred_style TEXT DEFAULT 'Casual',
                        favorite_color TEXT DEFAULT 'Navy',
                        created_at TEXT NOT NULL
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS clothing (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        color_name TEXT NOT NULL,
                        color_hex TEXT NOT NULL,
                        style TEXT NOT NULL,
                        occasion TEXT NOT NULL,
                        image_path TEXT NOT NULL,
                        is_resource INTEGER NOT NULL DEFAULT 1,
                        collar_ratio REAL NOT NULL DEFAULT 0.11,
                        shoulder_span_ratio REAL NOT NULL DEFAULT 0.54,
                        fit_multiplier REAL NOT NULL DEFAULT 1.0,
                        extra_attr TEXT DEFAULT '',
                        is_favorite INTEGER NOT NULL DEFAULT 0,
                        is_custom INTEGER NOT NULL DEFAULT 0,
                        gender TEXT NOT NULL DEFAULT 'MEN',
                        sleeve_type TEXT NOT NULL DEFAULT 'FULL',
                        garment_length TEXT NOT NULL DEFAULT 'STANDARD',
                        user_id INTEGER,
                        created_at TEXT NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                    );
                    """);

            ensureClothingColumn(stmt, "gender", "TEXT NOT NULL DEFAULT 'MEN'");
            ensureClothingColumn(stmt, "sleeve_type", "TEXT NOT NULL DEFAULT 'FULL'");
            ensureClothingColumn(stmt, "garment_length", "TEXT NOT NULL DEFAULT 'STANDARD'");

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS outfits (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        user_id INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        top_clothing_id INTEGER NOT NULL,
                        bottom_clothing_id INTEGER,
                        outer_clothing_id INTEGER,
                        occasion TEXT NOT NULL,
                        is_favorite INTEGER NOT NULL DEFAULT 0,
                        notes TEXT DEFAULT '',
                        created_at TEXT NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                        FOREIGN KEY (top_clothing_id) REFERENCES clothing(id) ON DELETE CASCADE,
                        FOREIGN KEY (bottom_clothing_id) REFERENCES clothing(id) ON DELETE SET NULL,
                        FOREIGN KEY (outer_clothing_id) REFERENCES clothing(id) ON DELETE SET NULL
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS saved_outfits (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        user_id INTEGER NOT NULL,
                        outfit_name TEXT NOT NULL,
                        clothing_id INTEGER,
                        clothing_name TEXT NOT NULL,
                        before_image_path TEXT NOT NULL,
                        after_image_path TEXT NOT NULL,
                        shoulder_width_px REAL NOT NULL DEFAULT 0,
                        torso_height_px REAL NOT NULL DEFAULT 0,
                        recommended_size TEXT DEFAULT 'M',
                        notes TEXT DEFAULT '',
                        created_at TEXT NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                        FOREIGN KEY (clothing_id) REFERENCES clothing(id) ON DELETE SET NULL
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS recommendations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        user_id INTEGER NOT NULL,
                        top_clothing_id INTEGER NOT NULL,
                        bottom_clothing_id INTEGER NOT NULL,
                        outer_clothing_id INTEGER,
                        occasion TEXT NOT NULL,
                        score REAL NOT NULL,
                        harmony_type TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        style_tip TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                        FOREIGN KEY (top_clothing_id) REFERENCES clothing(id) ON DELETE CASCADE,
                        FOREIGN KEY (bottom_clothing_id) REFERENCES clothing(id) ON DELETE CASCADE
                    );
                    """);

            seedDefaultData(conn);
            initialized = true;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to initialize SQLite database schema", e);
        }
    }

    public Connection getConnection() throws DatabaseException {
        try {
            Connection conn = DriverManager.getConnection(jdbcUrl);
            try (Statement s = conn.createStatement()) {
                s.execute("PRAGMA foreign_keys = ON;");
            }
            return conn;
        } catch (SQLException e) {
            throw new DatabaseException("Unable to open SQLite connection: " + jdbcUrl, e);
        }
    }

    private void seedDefaultData(Connection conn) throws SQLException {
        // Seed starter demo account if no users exist yet.
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            if (rs.next() && rs.getInt(1) == 0) {
                String sql = "INSERT INTO users (username, full_name, email, password_hash, preferred_style, favorite_color, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, "demo");
                    ps.setString(2, "Alex Rivera");
                    ps.setString(3, "demo@fitmirror.ai");
                    ps.setString(4, PasswordHasher.hash("Demo@123"));
                    ps.setString(5, "Smart Casual");
                    ps.setString(6, "Navy");
                    ps.setString(7, LocalDateTime.now().toString());
                    ps.executeUpdate();
                }
            }
        }

        // Ensure all built-in curated catalog garments exist (idempotent for existing DBs).
        insertSeedIfMissing(conn, "Obsidian Black Crew Tee", "TSHIRT", "Black", "#18181B", "Streetwear", "Casual", "/clothing/tshirt_obsidian_crew.png", 0.11, 0.53, 1.00, "Crew Neck", true);
        insertSeedIfMissing(conn, "Soft Lavender Essential Tee", "TSHIRT", "Lavender", "#A78BFA", "Minimalist", "Casual", "/clothing/tshirt_lavender_oversize.png", 0.11, 0.54, 1.04, "Relaxed Crew", true);
        insertSeedIfMissing(conn, "Crimson Pulse Athletic Tee", "TSHIRT", "Crimson", "#E11D48", "Sporty", "Party", "/clothing/tshirt_crimson_sport.png", 0.11, 0.52, 0.98, "V-Neck", false);
        insertSeedIfMissing(conn, "Ivory Studio Knit Tee", "TSHIRT", "White", "#F8FAFC", "Classic", "Casual", "/clothing/tshirt_ivory_minimal.png", 0.11, 0.53, 1.00, "Crew Neck", false);
        insertSeedIfMissing(conn, "Sage Relaxed Polo Tee", "TSHIRT", "Sage", "#6B9080", "Smart Casual", "Casual", "/clothing/tshirt_sage_relaxed.png", 0.11, 0.53, 1.02, "Polo Collar", false);
        insertSeedIfMissing(conn, "Breton Navy Striped Tee", "TSHIRT", "Navy Stripe", "#1E3A8A", "Classic", "Casual", "/clothing/tshirt_navy_stripe.png", 0.11, 0.53, 1.00, "Crew Neck", true);

        insertSeedIfMissing(conn, "Midnight Navy Oxford Shirt", "SHIRT", "Navy", "#1E3A8A", "Smart Casual", "Formal", "/clothing/shirt_navy_oxford.png", 0.12, 0.52, 1.02, "Button-Down Collar", true);
        insertSeedIfMissing(conn, "Sky Mist Linen Shirt", "SHIRT", "Sky Blue", "#38BDF8", "Tailored", "Casual", "/clothing/shirt_sky_linen.png", 0.12, 0.52, 1.02, "Spread Collar", false);
        insertSeedIfMissing(conn, "Velvet Plum Evening Shirt", "SHIRT", "Plum", "#7E22CE", "Evening", "Party", "/clothing/shirt_plum_party.png", 0.12, 0.52, 1.01, "Mandarin Collar", false);
        insertSeedIfMissing(conn, "Crisp White Poplin Dress Shirt", "SHIRT", "White", "#F8FAFC", "Executive", "Formal", "/clothing/shirt_white_poplin.png", 0.12, 0.52, 1.02, "Spread Collar", true);
        insertSeedIfMissing(conn, "Crimson Tartan Flannel Shirt", "SHIRT", "Crimson Plaid", "#B91C1C", "Streetwear", "Casual", "/clothing/shirt_flannel_check.png", 0.12, 0.52, 1.04, "Button-Down Collar", false);
        insertSeedIfMissing(conn, "Olive Twill Utility Overshirt", "SHIRT", "Olive", "#556B4A", "Urban", "Casual", "/clothing/shirt_olive_overshirt.png", 0.12, 0.52, 1.06, "Twin Pocket", false);

        insertSeedIfMissing(conn, "Tailored Charcoal Blazer", "JACKET", "Charcoal", "#334155", "Executive", "Formal", "/clothing/jacket_charcoal_blazer.png", 0.11, 0.54, 1.04, "Structured Blazer", true);
        insertSeedIfMissing(conn, "Indigo Heritage Denim Jacket", "JACKET", "Indigo", "#3730A3", "Urban", "Casual", "/clothing/jacket_denim_indigo.png", 0.11, 0.55, 1.05, "Trucker Jacket", false);
        insertSeedIfMissing(conn, "Rose-Burgundy Satin Bomber", "JACKET", "Burgundy", "#9D174D", "Trendy", "Party", "/clothing/jacket_burgundy_bomber.png", 0.11, 0.56, 1.06, "Bomber Jacket", false);
        insertSeedIfMissing(conn, "Matte Black Leather Jacket", "JACKET", "Black", "#1F2937", "Evening", "Party", "/clothing/jacket_black_leather.png", 0.11, 0.55, 1.05, "Biker Jacket", true);

        insertSeedIfMissing(conn, "Slate Charcoal Tailored Chinos", "TROUSERS", "Charcoal", "#334155", "Smart Casual", "Formal", "/clothing/trouser_charcoal_chino.png", 0.05, 0.80, 1.00, "Tailored Slim", false);
        insertSeedIfMissing(conn, "Deep Indigo Selvedge Jeans", "TROUSERS", "Indigo", "#1E3A8A", "Urban", "Casual", "/clothing/trouser_indigo_denim.png", 0.05, 0.80, 1.00, "Straight Fit", true);
        insertSeedIfMissing(conn, "Sand Beige Pleated Trousers", "TROUSERS", "Beige", "#D6C5A9", "Classic", "Formal", "/clothing/trouser_beige_tailored.png", 0.05, 0.80, 1.00, "Relaxed Pleated", false, "MEN", "NONE", "STANDARD");
        insertSeedIfMissing(conn, "Jet Black Evening Trousers", "TROUSERS", "Black", "#111827", "Evening", "Party", "/clothing/trouser_black_slim.png", 0.05, 0.80, 1.00, "Slim Tapered", false, "MEN", "NONE", "STANDARD");
        insertSeedIfMissing(conn, "Olive Ripstop Cargo Pants", "TROUSERS", "Olive", "#556B4A", "Utility", "Casual", "/clothing/trouser_cargo_olive.png", 0.05, 0.80, 1.03, "Cargo Utility", false, "MEN", "NONE", "STANDARD");

        // Ladies Tab Collection (Dresses, Ethnic & Bottoms)
        insertSeedIfMissing(conn, "Burgundy A-Line Midi Dress", "DRESS", "Burgundy", "#9D174D", "Chic", "Formal", "/clothing/dress_burgundy_midi.png", 0.11, 0.47, 1.02, "A-Line Midi", true, "LADIES", "HALF", "MIDI");
        insertSeedIfMissing(conn, "Sunburst Floral Sundress", "DRESS", "Yellow", "#EAB308", "Resort", "Casual", "/clothing/dress_floral_sun.png", 0.12, 0.39, 1.00, "Floral Sundress", true, "LADIES", "SLEEVELESS", "MIDI");
        insertSeedIfMissing(conn, "Emerald Satin Evening Gown", "DRESS", "Emerald", "#059669", "Evening", "Party", "/clothing/dress_emerald_gown.png", 0.12, 0.39, 1.03, "Floor-Length Gown", true, "LADIES", "SLEEVELESS", "MAXI");
        insertSeedIfMissing(conn, "Royal Indigo Embroidered Kurti", "DRESS", "Indigo", "#3730A3", "Ethnic", "Casual", "/clothing/dress_indigo_kurti.png", 0.11, 0.47, 1.02, "Embroidered Kurti", false, "LADIES", "FULL", "KNEE");
        insertSeedIfMissing(conn, "High-Rise Women's Slim Jeans", "TROUSERS", "Royal Blue", "#2563EB", "Chic", "Casual", "/clothing/womens_slim_jeans.png", 0.05, 0.80, 1.00, "High-Rise Slim", false, "LADIES", "NONE", "STANDARD");
        insertSeedIfMissing(conn, "Rose Pearl Silk Palazzo Pants", "TROUSERS", "Rose", "#DB2777", "Resort", "Party", "/clothing/womens_palazzo.png", 0.05, 0.80, 1.05, "Wide-Leg Palazzo", true, "LADIES", "NONE", "STANDARD");
    }

    private void ensureClothingColumn(Statement stmt, String column, String definition) {
        try {
            stmt.execute("ALTER TABLE clothing ADD COLUMN " + column + " " + definition + ";");
        } catch (SQLException ignored) {
            // Column already exists on upgraded DB.
        }
    }

    private void insertSeedIfMissing(Connection conn, String name, String type, String colorName, String colorHex,
                                     String style, String occasion, String imagePath,
                                     double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                                     String extraAttr, boolean favorite) throws SQLException {
        String sType = "TSHIRT".equals(type) ? "HALF" : "TROUSERS".equals(type) ? "NONE" : "FULL";
        insertSeedIfMissing(conn, name, type, colorName, colorHex, style, occasion, imagePath,
                collarRatio, shoulderSpanRatio, fitMultiplier, extraAttr, favorite, "MEN", sType, "STANDARD");
    }

    private void insertSeedIfMissing(Connection conn, String name, String type, String colorName, String colorHex,
                                     String style, String occasion, String imagePath,
                                     double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                                     String extraAttr, boolean favorite, String gender, String sleeveType,
                                     String garmentLength) throws SQLException {
        try (PreparedStatement chk = conn.prepareStatement("SELECT 1 FROM clothing WHERE image_path = ? AND is_resource = 1 LIMIT 1")) {
            chk.setString(1, imagePath);
            try (ResultSet rs = chk.executeQuery()) {
                if (rs.next()) {
                    try (PreparedStatement upd = conn.prepareStatement(
                            "UPDATE clothing SET gender = ?, sleeve_type = ?, garment_length = ?, collar_ratio = ?, shoulder_span_ratio = ? WHERE image_path = ? AND is_resource = 1")) {
                        upd.setString(1, gender);
                        upd.setString(2, sleeveType);
                        upd.setString(3, garmentLength);
                        upd.setDouble(4, collarRatio);
                        upd.setDouble(5, shoulderSpanRatio);
                        upd.setString(6, imagePath);
                        upd.executeUpdate();
                    }
                    return;
                }
            }
        }
        insertCatalogSeed(conn, name, type, colorName, colorHex, style, occasion, imagePath,
                collarRatio, shoulderSpanRatio, fitMultiplier, extraAttr, favorite, gender, sleeveType, garmentLength);
    }

    private void insertCatalogSeed(Connection conn, String name, String type, String colorName, String colorHex,
                                   String style, String occasion, String imagePath,
                                   double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                                   String extraAttr, boolean favorite, String gender, String sleeveType,
                                   String garmentLength) throws SQLException {
        String sql = """
                INSERT INTO clothing (name, type, color_name, color_hex, style, occasion, image_path,
                    is_resource, collar_ratio, shoulder_span_ratio, fit_multiplier, extra_attr,
                    is_favorite, is_custom, gender, sleeve_type, garment_length, user_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?, 0, ?, ?, ?, NULL, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, type);
            ps.setString(3, colorName);
            ps.setString(4, colorHex);
            ps.setString(5, style);
            ps.setString(6, occasion);
            ps.setString(7, imagePath);
            ps.setDouble(8, collarRatio);
            ps.setDouble(9, shoulderSpanRatio);
            ps.setDouble(10, fitMultiplier);
            ps.setString(11, extraAttr);
            ps.setInt(12, favorite ? 1 : 0);
            ps.setString(13, gender);
            ps.setString(14, sleeveType);
            ps.setString(15, garmentLength);
            ps.setString(16, LocalDateTime.now().toString());
            ps.executeUpdate();
        }
    }

    // ==================== USER OPERATIONS ====================

    public User createUser(User user) throws DatabaseException {
        String sql = """
                INSERT INTO users (username, full_name, email, password_hash, preferred_style, favorite_color, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getFullName());
            ps.setString(3, user.getEmail());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getPreferredStyle());
            ps.setString(6, user.getFavoriteColor());
            String created = user.getCreatedAt() != null ? user.getCreatedAt() : LocalDateTime.now().toString();
            ps.setString(7, created);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    user.setId(keys.getInt(1));
                }
            }
            user.setCreatedAt(created);
            return user;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to create user: " + e.getMessage(), e);
        }
    }

    public Optional<User> findUserByUsernameOrEmail(String identifier) throws DatabaseException {
        String sql = "SELECT * FROM users WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?) LIMIT 1";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, identifier);
            ps.setString(2, identifier);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUser(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to query user", e);
        }
    }

    public void updateUserPreferences(int userId, String preferredStyle, String favoriteColor) throws DatabaseException {
        String sql = "UPDATE users SET preferred_style = ?, favorite_color = ? WHERE id = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, preferredStyle);
            ps.setString(2, favoriteColor);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to update user preferences", e);
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("preferred_style"),
                rs.getString("favorite_color"),
                rs.getString("created_at")
        );
    }

    // ==================== CLOTHING OPERATIONS ====================

    public List<Clothing> getAllClothing(Integer userId) throws DatabaseException {
        String sql = """
                SELECT * FROM clothing
                WHERE user_id IS NULL OR user_id = ?
                ORDER BY is_favorite DESC, type ASC, id ASC
                """;
        List<Clothing> list = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) {
                ps.setInt(1, userId);
            } else {
                ps.setNull(1, Types.INTEGER);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapClothing(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to load clothing items", e);
        }
    }

    public Clothing insertClothing(Clothing item) throws DatabaseException {
        String sql = """
                INSERT INTO clothing (name, type, color_name, color_hex, style, occasion, image_path,
                    is_resource, collar_ratio, shoulder_span_ratio, fit_multiplier, extra_attr,
                    is_favorite, is_custom, gender, sleeve_type, garment_length, user_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, item.getName());
            ps.setString(2, item.getTypeCode());
            ps.setString(3, item.getColorName());
            ps.setString(4, item.getColorHex());
            ps.setString(5, item.getStyle());
            ps.setString(6, item.getOccasion());
            ps.setString(7, item.getImagePath());
            ps.setInt(8, item.isResourceAsset() ? 1 : 0);
            ps.setDouble(9, item.getCollarRatio());
            ps.setDouble(10, item.getShoulderSpanRatio());
            ps.setDouble(11, item.getFitMultiplier());
            ps.setString(12, item.getExtraAttribute());
            ps.setInt(13, item.isFavorite() ? 1 : 0);
            ps.setInt(14, item.isCustomAdded() ? 1 : 0);
            ps.setString(15, item.getGender());
            ps.setString(16, item.getSleeveType());
            ps.setString(17, item.getGarmentLength());
            if (item.getOwnerUserId() != null) {
                ps.setInt(18, item.getOwnerUserId());
            } else {
                ps.setNull(18, Types.INTEGER);
            }
            ps.setString(19, LocalDateTime.now().toString());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    item.setId(keys.getInt(1));
                }
            }
            return item;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to insert clothing item", e);
        }
    }

    public void toggleClothingFavorite(int clothingId, boolean favorite) throws DatabaseException {
        String sql = "UPDATE clothing SET is_favorite = ? WHERE id = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, favorite ? 1 : 0);
            ps.setInt(2, clothingId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to update clothing favorite flag", e);
        }
    }

    public void deleteClothing(int clothingId) throws DatabaseException {
        String sql = "DELETE FROM clothing WHERE id = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clothingId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to delete clothing item", e);
        }
    }

    private Clothing mapClothing(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String name = rs.getString("name");
        String type = rs.getString("type");
        String colorName = rs.getString("color_name");
        String colorHex = rs.getString("color_hex");
        String style = rs.getString("style");
        String occasion = rs.getString("occasion");
        String imagePath = rs.getString("image_path");
        boolean isResource = rs.getInt("is_resource") == 1;
        double collarRatio = rs.getDouble("collar_ratio");
        double shoulderSpanRatio = rs.getDouble("shoulder_span_ratio");
        double fitMultiplier = rs.getDouble("fit_multiplier");
        String extraAttr = rs.getString("extra_attr");
        boolean isFav = rs.getInt("is_favorite") == 1;
        boolean isCustom = rs.getInt("is_custom") == 1;
        int uid = rs.getInt("user_id");
        Integer ownerId = rs.wasNull() ? null : uid;

        Clothing item = switch (type.toUpperCase()) {
            case "SHIRT" -> new Shirt(id, name, colorName, colorHex, style, occasion, imagePath, isResource,
                    collarRatio, shoulderSpanRatio, fitMultiplier, isFav, isCustom, extraAttr);
            case "JACKET" -> new Jacket(id, name, colorName, colorHex, style, occasion, imagePath, isResource,
                    collarRatio, shoulderSpanRatio, fitMultiplier, isFav, isCustom, extraAttr);
            case "DRESS" -> new Dress(id, name, colorName, colorHex, style, occasion, imagePath, isResource,
                    collarRatio, shoulderSpanRatio, fitMultiplier, isFav, isCustom, extraAttr);
            case "TROUSERS" -> new Trousers(id, name, colorName, colorHex, style, occasion, imagePath, isResource,
                    collarRatio, shoulderSpanRatio, fitMultiplier, isFav, isCustom, extraAttr);
            default -> new TShirt(id, name, colorName, colorHex, style, occasion, imagePath, isResource,
                    collarRatio, shoulderSpanRatio, fitMultiplier, isFav, isCustom, extraAttr);
        };
        try {
            String gen = rs.getString("gender");
            if (gen != null) item.setGender(gen);
            String st = rs.getString("sleeve_type");
            if (st != null) item.setSleeveType(st);
            String gl = rs.getString("garment_length");
            if (gl != null) item.setGarmentLength(gl);
        } catch (SQLException ignored) {
            // Backward compatibility if column missing in old projection.
        }
        item.setOwnerUserId(ownerId);
        return item;
    }

    // ==================== OUTFITS (WARDROBE COMBINATIONS) ====================

    public Outfit insertOutfit(Outfit outfit) throws DatabaseException {
        String sql = """
                INSERT INTO outfits (user_id, name, top_clothing_id, bottom_clothing_id, outer_clothing_id,
                    occasion, is_favorite, notes, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, outfit.getUserId());
            ps.setString(2, outfit.getName());
            ps.setInt(3, outfit.getTop().getId());
            if (outfit.getBottom() != null) {
                ps.setInt(4, outfit.getBottom().getId());
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            if (outfit.getOuterwear() != null) {
                ps.setInt(5, outfit.getOuterwear().getId());
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            ps.setString(6, outfit.getOccasion());
            ps.setInt(7, outfit.isFavorite() ? 1 : 0);
            ps.setString(8, outfit.getNotes() != null ? outfit.getNotes() : "");
            String created = outfit.getCreatedAt() != null ? outfit.getCreatedAt() : LocalDateTime.now().toString();
            ps.setString(9, created);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    outfit.setId(keys.getInt(1));
                }
            }
            outfit.setCreatedAt(created);
            return outfit;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to save outfit combination", e);
        }
    }

    public List<Outfit> getOutfitsForUser(int userId) throws DatabaseException {
        List<Clothing> allClothing = getAllClothing(userId);
        Map<Integer, Clothing> byId = new HashMap<>();
        for (Clothing c : allClothing) {
            byId.put(c.getId(), c);
        }
        String sql = "SELECT * FROM outfits WHERE user_id = ? ORDER BY is_favorite DESC, id DESC";
        List<Outfit> results = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Clothing top = byId.get(rs.getInt("top_clothing_id"));
                    int bottomId = rs.getInt("bottom_clothing_id");
                    Clothing bottom = rs.wasNull() ? null : byId.get(bottomId);
                    int outerId = rs.getInt("outer_clothing_id");
                    Clothing outer = rs.wasNull() ? null : byId.get(outerId);
                    results.add(new Outfit(
                            rs.getInt("id"),
                            rs.getInt("user_id"),
                            rs.getString("name"),
                            top,
                            bottom,
                            outer,
                            rs.getString("occasion"),
                            rs.getInt("is_favorite") == 1,
                            rs.getString("notes"),
                            rs.getString("created_at")
                    ));
                }
            }
            return results;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to load user outfits", e);
        }
    }

    public void deleteOutfit(int outfitId) throws DatabaseException {
        String sql = "DELETE FROM outfits WHERE id = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, outfitId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to delete outfit", e);
        }
    }

    // ==================== SAVED TRY-ON RESULTS ====================

    public SavedOutfit insertSavedOutfit(SavedOutfit saved) throws DatabaseException {
        String sql = """
                INSERT INTO saved_outfits (user_id, outfit_name, clothing_id, clothing_name,
                    before_image_path, after_image_path, shoulder_width_px, torso_height_px,
                    recommended_size, notes, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, saved.getUserId());
            ps.setString(2, saved.getOutfitName());
            if (saved.getClothingId() > 0) {
                ps.setInt(3, saved.getClothingId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setString(4, saved.getClothingName());
            ps.setString(5, saved.getBeforeImagePath());
            ps.setString(6, saved.getAfterImagePath());
            ps.setDouble(7, saved.getShoulderWidthPx());
            ps.setDouble(8, saved.getTorsoHeightPx());
            ps.setString(9, saved.getRecommendedSize() != null ? saved.getRecommendedSize() : "M");
            ps.setString(10, saved.getNotes() != null ? saved.getNotes() : "");
            String created = saved.getCreatedAt() != null ? saved.getCreatedAt() : LocalDateTime.now().toString();
            ps.setString(11, created);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    saved.setId(keys.getInt(1));
                }
            }
            saved.setCreatedAt(created);
            return saved;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to persist saved try-on outfit", e);
        }
    }

    public List<SavedOutfit> getSavedOutfitsForUser(int userId) throws DatabaseException {
        String sql = "SELECT * FROM saved_outfits WHERE user_id = ? ORDER BY id DESC";
        List<SavedOutfit> list = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cid = rs.getInt("clothing_id");
                    list.add(new SavedOutfit(
                            rs.getInt("id"),
                            rs.getInt("user_id"),
                            rs.getString("outfit_name"),
                            rs.wasNull() ? 0 : cid,
                            rs.getString("clothing_name"),
                            rs.getString("before_image_path"),
                            rs.getString("after_image_path"),
                            rs.getDouble("shoulder_width_px"),
                            rs.getDouble("torso_height_px"),
                            rs.getString("recommended_size"),
                            rs.getString("notes"),
                            rs.getString("created_at")
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to fetch saved try-on outfits", e);
        }
    }

    public void deleteSavedOutfit(int savedId) throws DatabaseException {
        String sql = "DELETE FROM saved_outfits WHERE id = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, savedId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to delete saved outfit", e);
        }
    }

    // ==================== AI RECOMMENDATIONS ====================

    public OutfitRecommendation insertRecommendation(OutfitRecommendation rec) throws DatabaseException {
        String sql = """
                INSERT INTO recommendations (user_id, top_clothing_id, bottom_clothing_id, outer_clothing_id,
                    occasion, score, harmony_type, reason, style_tip, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, rec.getUserId());
            ps.setInt(2, rec.getTopGarment().getId());
            ps.setInt(3, rec.getBottomGarment().getId());
            if (rec.getOptionalOuterwear() != null) {
                ps.setInt(4, rec.getOptionalOuterwear().getId());
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            ps.setString(5, rec.getOccasion());
            ps.setDouble(6, rec.getCompatibilityScore());
            ps.setString(7, rec.getColorHarmonyType());
            ps.setString(8, rec.getReason());
            ps.setString(9, rec.getStyleTip());
            String created = rec.getCreatedAt() != null ? rec.getCreatedAt() : LocalDateTime.now().toString();
            ps.setString(10, created);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    rec.setId(keys.getInt(1));
                }
            }
            rec.setCreatedAt(created);
            return rec;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to persist AI recommendation", e);
        }
    }

    public List<OutfitRecommendation> getRecommendationsForUser(int userId) throws DatabaseException {
        List<Clothing> allClothing = getAllClothing(userId);
        Map<Integer, Clothing> byId = new HashMap<>();
        for (Clothing c : allClothing) {
            byId.put(c.getId(), c);
        }
        String sql = "SELECT * FROM recommendations WHERE user_id = ? ORDER BY id DESC LIMIT 30";
        List<OutfitRecommendation> list = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Clothing top = byId.get(rs.getInt("top_clothing_id"));
                    Clothing bottom = byId.get(rs.getInt("bottom_clothing_id"));
                    int outerId = rs.getInt("outer_clothing_id");
                    Clothing outer = rs.wasNull() ? null : byId.get(outerId);
                    if (top != null && bottom != null) {
                        list.add(new OutfitRecommendation(
                                rs.getInt("id"),
                                rs.getInt("user_id"),
                                top,
                                bottom,
                                outer,
                                rs.getString("occasion"),
                                rs.getDouble("score"),
                                rs.getString("harmony_type"),
                                rs.getString("reason"),
                                rs.getString("style_tip"),
                                rs.getString("created_at")
                        ));
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to load saved recommendations", e);
        }
    }
}
