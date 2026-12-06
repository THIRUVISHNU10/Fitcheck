import {
  BrowserPoseEngine,
  Garment3DMeshViewer,
  renderOverlayOnCanvas,
  smoothLandmarks
} from "./pose3d.js";

// ==================== CATALOG SEED ====================
const DEFAULT_CATALOG = [
  { id: 1, name: "Obsidian Black Crew Tee", type: "TSHIRT", gender: "MEN", sleeveType: "HALF", garmentLength: "STANDARD", colorName: "Black", colorHex: "#18181B", style: "Streetwear", occasion: "Casual", src: "./assets/clothing/tshirt_obsidian_crew.png", backSrc: "./assets/clothing/tshirt_obsidian_crew_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.53, fitDefault: 1.00, favorite: true, custom: false },
  { id: 2, name: "Soft Lavender Essential Tee", type: "TSHIRT", gender: "MEN", sleeveType: "HALF", garmentLength: "STANDARD", colorName: "Lavender", colorHex: "#A78BFA", style: "Minimalist", occasion: "Casual", src: "./assets/clothing/tshirt_lavender_oversize.png", backSrc: "./assets/clothing/tshirt_lavender_oversize_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.54, fitDefault: 1.04, favorite: true, custom: false },
  { id: 3, name: "Crimson Pulse Athletic Tee", type: "TSHIRT", gender: "MEN", sleeveType: "HALF", garmentLength: "STANDARD", colorName: "Crimson", colorHex: "#E11D48", style: "Sporty", occasion: "Party", src: "./assets/clothing/tshirt_crimson_sport.png", backSrc: "./assets/clothing/tshirt_crimson_sport_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.52, fitDefault: 0.98, favorite: false, custom: false },
  { id: 4, name: "Ivory Studio Knit Tee", type: "TSHIRT", gender: "MEN", sleeveType: "HALF", garmentLength: "STANDARD", colorName: "White", colorHex: "#F8FAFC", style: "Classic", occasion: "Casual", src: "./assets/clothing/tshirt_ivory_minimal.png", backSrc: "./assets/clothing/tshirt_ivory_minimal_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.53, fitDefault: 1.00, favorite: false, custom: false },

  { id: 5, name: "Midnight Navy Oxford Shirt", type: "SHIRT", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Navy", colorHex: "#1E3A8A", style: "Smart Casual", occasion: "Formal", src: "./assets/clothing/shirt_navy_oxford.png", backSrc: "./assets/clothing/shirt_navy_oxford_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.52, fitDefault: 1.05, favorite: true, custom: false },
  { id: 6, name: "Sky Mist Linen Shirt", type: "SHIRT", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Sky Blue", colorHex: "#38BDF8", style: "Tailored", occasion: "Casual", src: "./assets/clothing/shirt_sky_linen.png", backSrc: "./assets/clothing/shirt_sky_linen_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.52, fitDefault: 1.05, favorite: false, custom: false },
  { id: 7, name: "Velvet Plum Evening Shirt", type: "SHIRT", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Plum", colorHex: "#7E22CE", style: "Evening", occasion: "Party", src: "./assets/clothing/shirt_plum_party.png", backSrc: "./assets/clothing/shirt_plum_party_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.52, fitDefault: 1.04, favorite: false, custom: false },

  { id: 8, name: "Tailored Charcoal Blazer", type: "JACKET", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Charcoal", colorHex: "#334155", style: "Executive", occasion: "Formal", src: "./assets/clothing/jacket_charcoal_blazer.png", backSrc: "./assets/clothing/jacket_charcoal_blazer_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.54, fitDefault: 1.13, favorite: true, custom: false },
  { id: 9, name: "Indigo Heritage Denim Jacket", type: "JACKET", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Indigo", colorHex: "#3730A3", style: "Urban", occasion: "Casual", src: "./assets/clothing/jacket_denim_indigo.png", backSrc: "./assets/clothing/jacket_denim_indigo_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.55, fitDefault: 1.14, favorite: false, custom: false },
  { id: 10, name: "Rose-Burgundy Satin Bomber", type: "JACKET", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Burgundy", colorHex: "#9D174D", style: "Trendy", occasion: "Party", src: "./assets/clothing/jacket_burgundy_bomber.png", backSrc: "./assets/clothing/jacket_burgundy_bomber_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.56, fitDefault: 1.15, favorite: false, custom: false },

  { id: 11, name: "Slate Charcoal Tailored Chinos", type: "TROUSERS", gender: "MEN", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Charcoal", colorHex: "#334155", style: "Smart Casual", occasion: "Formal", src: "./assets/clothing/trouser_charcoal_chino.png", backSrc: "./assets/clothing/trouser_charcoal_chino_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.0, favorite: false, custom: false },
  { id: 12, name: "Slim Fit Indigo Jeans", type: "TROUSERS", gender: "MEN", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Indigo", colorHex: "#1E3A8A", style: "Urban", occasion: "Casual", src: "./assets/clothing/trouser_indigo_denim.png", backSrc: "./assets/clothing/trouser_indigo_denim_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.0, favorite: true, custom: false },
  { id: 13, name: "Sand Beige Pleated Trousers", type: "TROUSERS", gender: "MEN", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Beige", colorHex: "#D6C5A9", style: "Classic", occasion: "Formal", src: "./assets/clothing/trouser_beige_tailored.png", backSrc: "./assets/clothing/trouser_beige_tailored_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.0, favorite: false, custom: false },
  { id: 14, name: "Jet Black Evening Trousers", type: "TROUSERS", gender: "MEN", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Black", colorHex: "#111827", style: "Evening", occasion: "Party", src: "./assets/clothing/trouser_black_slim.png", backSrc: "./assets/clothing/trouser_black_slim_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.0, favorite: false, custom: false },

  { id: 15, name: "Sage Relaxed Polo Tee", type: "TSHIRT", gender: "MEN", sleeveType: "HALF", garmentLength: "STANDARD", colorName: "Sage", colorHex: "#6B9080", style: "Casual", occasion: "Casual", src: "./assets/clothing/tshirt_sage_relaxed.png", backSrc: "./assets/clothing/tshirt_sage_relaxed_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.53, fitDefault: 1.02, favorite: false, custom: false },
  { id: 16, name: "Breton Navy Striped Tee", type: "TSHIRT", gender: "MEN", sleeveType: "HALF", garmentLength: "STANDARD", colorName: "Navy Stripe", colorHex: "#1E3A8A", style: "Classic", occasion: "Casual", src: "./assets/clothing/tshirt_navy_stripe.png", backSrc: "./assets/clothing/tshirt_navy_stripe_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.53, fitDefault: 1.00, favorite: true, custom: false },
  { id: 17, name: "Crisp White Poplin Dress Shirt", type: "SHIRT", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "White", colorHex: "#F8FAFC", style: "Executive", occasion: "Formal", src: "./assets/clothing/shirt_white_poplin.png", backSrc: "./assets/clothing/shirt_white_poplin_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.52, fitDefault: 1.05, favorite: true, custom: false },
  { id: 18, name: "Crimson Tartan Flannel Shirt", type: "SHIRT", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Crimson", colorHex: "#B91C1C", style: "Streetwear", occasion: "Casual", src: "./assets/clothing/shirt_flannel_check.png", backSrc: "./assets/clothing/shirt_flannel_check_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.52, fitDefault: 1.06, favorite: false, custom: false },
  { id: 19, name: "Olive Twill Utility Overshirt", type: "SHIRT", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Olive", colorHex: "#556B4A", style: "Urban", occasion: "Casual", src: "./assets/clothing/shirt_olive_overshirt.png", backSrc: "./assets/clothing/shirt_olive_overshirt_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.52, fitDefault: 1.07, favorite: false, custom: false },
  { id: 20, name: "Matte Black Leather Jacket", type: "JACKET", gender: "MEN", sleeveType: "FULL", garmentLength: "STANDARD", colorName: "Black", colorHex: "#1F2937", style: "Biker", occasion: "Party", src: "./assets/clothing/jacket_black_leather.png", backSrc: "./assets/clothing/jacket_black_leather_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.55, fitDefault: 1.14, favorite: true, custom: false },
  { id: 21, name: "Olive Ripstop Cargo Pants", type: "TROUSERS", gender: "MEN", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Olive", colorHex: "#556B4A", style: "Utility", occasion: "Casual", src: "./assets/clothing/trouser_cargo_olive.png", backSrc: "./assets/clothing/trouser_cargo_olive_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.03, favorite: false, custom: false },

  // Dedicated Ladies Tab & Dresses + Bottoms Collection
  { id: 22, name: "Burgundy A-Line Midi Dress", type: "DRESS", gender: "LADIES", sleeveType: "HALF", garmentLength: "MIDI", colorName: "Burgundy", colorHex: "#9D174D", style: "Chic", occasion: "Formal", src: "./assets/clothing/dress_burgundy_midi.png", backSrc: "./assets/clothing/dress_burgundy_midi_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.47, fitDefault: 1.02, favorite: true, custom: false },
  { id: 23, name: "Sunburst Floral Sundress", type: "DRESS", gender: "LADIES", sleeveType: "SLEEVELESS", garmentLength: "MIDI", colorName: "Yellow", colorHex: "#EAB308", style: "Resort", occasion: "Casual", src: "./assets/clothing/dress_floral_sun.png", backSrc: "./assets/clothing/dress_floral_sun_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.39, fitDefault: 1.00, favorite: true, custom: false },
  { id: 24, name: "Emerald Satin Evening Gown", type: "DRESS", gender: "LADIES", sleeveType: "SLEEVELESS", garmentLength: "MAXI", colorName: "Emerald", colorHex: "#059669", style: "Evening", occasion: "Party", src: "./assets/clothing/dress_emerald_gown.png", backSrc: "./assets/clothing/dress_emerald_gown_back.png", collarRatio: 0.12, shoulderSpanRatio: 0.39, fitDefault: 1.03, favorite: true, custom: false },
  { id: 25, name: "Royal Indigo Embroidered Kurti", type: "DRESS", gender: "LADIES", sleeveType: "FULL", garmentLength: "KNEE", colorName: "Indigo", colorHex: "#3730A3", style: "Ethnic", occasion: "Casual", src: "./assets/clothing/dress_indigo_kurti.png", backSrc: "./assets/clothing/dress_indigo_kurti_back.png", collarRatio: 0.11, shoulderSpanRatio: 0.47, fitDefault: 1.02, favorite: false, custom: false },
  { id: 26, name: "High-Rise Women's Slim Jeans", type: "TROUSERS", gender: "LADIES", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Royal Blue", colorHex: "#2563EB", style: "Chic", occasion: "Casual", src: "./assets/clothing/womens_slim_jeans.png", backSrc: "./assets/clothing/womens_slim_jeans_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.00, favorite: false, custom: false },
  { id: 27, name: "Rose Pearl Silk Palazzo Pants", type: "TROUSERS", gender: "LADIES", sleeveType: "NONE", garmentLength: "STANDARD", colorName: "Rose", colorHex: "#DB2777", style: "Resort", occasion: "Party", src: "./assets/clothing/womens_palazzo.png", backSrc: "./assets/clothing/womens_palazzo_back.png", collarRatio: 0.05, shoulderSpanRatio: 0.80, fitDefault: 1.05, favorite: true, custom: false }
];

const KEYS = {
  USERS: "fitmirror_users_v1",
  CLOTHING: "fitmirror_clothing_v1",
  COMBOS: "fitmirror_combos_v1",
  SAVED: "fitmirror_saved_v1",
  SESSION: "fitmirror_session_v1"
};

const imageCache = new Map();
function loadImage(src) {
  if (imageCache.has(src)) return Promise.resolve(imageCache.get(src));
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.onload = () => {
      imageCache.set(src, img);
      resolve(img);
    };
    img.onerror = () => reject(new Error("Failed to load image: " + src));
    img.src = src;
  });
}

async function hashPassword(password) {
  if (window.crypto?.subtle) {
    const data = new TextEncoder().encode("fitmirror_salt:" + password);
    const hash = await crypto.subtle.digest("SHA-256", data);
    return Array.from(new Uint8Array(hash)).map((b) => b.toString(16).padStart(2, "0")).join("");
  }
  // Safe fallback for non-HTTPS local preview testing
  let acc = 2166136261;
  for (let i = 0; i < password.length; i++) {
    acc ^= password.charCodeAt(i);
    acc = Math.imul(acc, 16777619);
  }
  return "h_" + (acc >>> 0).toString(16);
}

function readJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch {
    return fallback;
  }
}

function writeJson(key, val) {
  try {
    localStorage.setItem(key, JSON.stringify(val));
    return true;
  } catch {
    return false;
  }
}

// ==================== APPLICATION STATE ====================
const state = {
  user: null,
  clothing: [],
  combos: [],
  savedOutfits: [],
  activeView: "dashboard",
  activePhotoCanvas: null,
  activePhotoLabel: "No photo loaded",
  activePose: null,
  activeTop: null,
  pinnedA: null, // { dataUrl, label }
  compareABMode: false,
  beforeAfterMode: false,
  tryonCategory: "ALL",
  tryonGender: "ALL",
  colCategory: "ALL",
  colGender: "ALL",
  warCategory: "ALL",
  warGender: "ALL",
  camGender: "ALL",
  camCategory: "ALL",
  camStream: null,
  camRunning: false,
  camRafId: null,
  camTick: 0,
  camLastPose: null
};

const poseEngine = new BrowserPoseEngine();
let tryon3DViewer = null;
let cam3DViewer = null;

// ==================== INITIALIZATION ====================
async function boot() {
  await seedStorage();
  bindAuthEvents();
  bindNavigationEvents();
  bindUploadEvents();
  bindTryOnEvents();
  bindCameraEvents();
  bindCollectionAndWardrobeEvents();
  bindRecommendationEvents();
  bindSavedAndProfileEvents();

  poseEngine.init((statusText) => {
    const authStatus = document.getElementById("auth-ai-status");
    const topAiPill = document.getElementById("topbar-ai-pill");
    const badge = document.getElementById("tryon-engine-badge");
    if (authStatus) authStatus.textContent = "AI Status: " + statusText;
    if (topAiPill) topAiPill.textContent = poseEngine.ready ? "MediaPipe 3D AI" : "Vision Fallback";
    if (badge) badge.textContent = poseEngine.ready ? "MEDIAPIPE 3D" : "CONTOUR CV";
  });

  const sessionUser = readJson(KEYS.SESSION, null);
  if (sessionUser) {
    const users = readJson(KEYS.USERS, []);
    const found = users.find((u) => u.id === sessionUser.id);
    if (found) {
      enterDashboard(found);
      return;
    }
  }
  showAuthScreen();
}

async function loadGarmentPair(item) {
  if (!item) return { frontImg: null, backImg: null };
  const frontImg = await loadImage(item.src);
  let backImg = frontImg;
  if (item.backSrc) {
    try {
      backImg = await loadImage(item.backSrc);
    } catch {
      backImg = frontImg;
    }
  }
  return { frontImg, backImg };
}

function resolveIsBack(viewSide, pose) {
  if (viewSide === "BACK") return true;
  if (viewSide === "FRONT") return false;
  return Boolean(pose?.backFacing);
}

async function seedStorage() {
  let users = readJson(KEYS.USERS, null);
  if (!users || users.length === 0) {
    users = [{
      id: 1,
      username: "demo",
      fullName: "Alex Rivera",
      email: "demo@fitmirror.ai",
      passwordHash: await hashPassword("Demo@123"),
      preferredStyle: "Smart Casual",
      favoriteColor: "Navy",
      createdAt: new Date().toISOString()
    }];
    writeJson(KEYS.USERS, users);
  }
  let catalog = readJson(KEYS.CLOTHING, null);
  if (!catalog || catalog.length === 0) {
    writeJson(KEYS.CLOTHING, DEFAULT_CATALOG);
    return;
  }
  // Merge new built-in garments and backfill gender, sleeveType, garmentLength & backSrc for returning users
  const byId = new Map(DEFAULT_CATALOG.map((item) => [item.id, item]));
  let updated = false;
  catalog = catalog.map((item) => {
    const seed = !item.custom ? byId.get(item.id) : null;
    if (seed && (
      item.backSrc !== seed.backSrc ||
      item.gender !== seed.gender ||
      item.sleeveType !== seed.sleeveType ||
      item.garmentLength !== seed.garmentLength ||
      item.name !== seed.name
    )) {
      updated = true;
      return {
        ...item,
        name: seed.name,
        gender: seed.gender,
        sleeveType: seed.sleeveType,
        garmentLength: seed.garmentLength,
        backSrc: seed.backSrc,
        collarRatio: seed.collarRatio,
        shoulderSpanRatio: seed.shoulderSpanRatio
      };
    }
    return item;
  });
  for (const seed of DEFAULT_CATALOG) {
    if (!catalog.some((c) => c.id === seed.id || (!c.custom && c.name === seed.name))) {
      catalog.push(seed);
      updated = true;
    }
  }
  if (updated) writeJson(KEYS.CLOTHING, catalog);
}

function loadUserData() {
  const allClothing = readJson(KEYS.CLOTHING, DEFAULT_CATALOG);
  state.clothing = allClothing.filter((c) => !c.ownerId || c.ownerId === state.user.id);
  state.combos = readJson(KEYS.COMBOS, []).filter((o) => o.userId === state.user.id);
  state.savedOutfits = readJson(KEYS.SAVED, []).filter((s) => s.userId === state.user.id);
}

// ==================== MODULE 1: AUTHENTICATION ====================
function bindAuthEvents() {
  const tabLogin = document.getElementById("tab-login");
  const tabReg = document.getElementById("tab-register");
  const loginForm = document.getElementById("login-form");
  const regForm = document.getElementById("register-form");
  const heading = document.getElementById("auth-heading");
  const errBox = document.getElementById("auth-error");

  const setErr = (msg) => {
    if (!msg) {
      errBox.classList.add("hidden");
    } else {
      errBox.textContent = msg;
      errBox.classList.remove("hidden");
    }
  };

  tabLogin.addEventListener("click", () => {
    tabLogin.classList.add("active");
    tabReg.classList.remove("active");
    loginForm.classList.remove("hidden");
    regForm.classList.add("hidden");
    heading.textContent = "Welcome Back";
    setErr("");
  });

  tabReg.addEventListener("click", () => {
    tabReg.classList.add("active");
    tabLogin.classList.remove("active");
    regForm.classList.remove("hidden");
    loginForm.classList.add("hidden");
    heading.textContent = "Join FitMirror AR";
    setErr("");
  });

  document.getElementById("btn-demo-fill").addEventListener("click", () => {
    document.getElementById("login-identifier").value = "demo";
    document.getElementById("login-password").value = "Demo@123";
    setErr("");
  });

  loginForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const idf = document.getElementById("login-identifier").value.trim().toLowerCase();
    const pwd = document.getElementById("login-password").value;
    const users = readJson(KEYS.USERS, []);
    const hash = await hashPassword(pwd);
    const match = users.find((u) => (u.username.toLowerCase() === idf || u.email.toLowerCase() === idf) && u.passwordHash === hash);
    if (!match) {
      setErr("Invalid username/email or password.");
      return;
    }
    setErr("");
    writeJson(KEYS.SESSION, { id: match.id });
    enterDashboard(match);
  });

  regForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fullName = document.getElementById("reg-fullname").value.trim();
    const username = document.getElementById("reg-username").value.trim();
    const email = document.getElementById("reg-email").value.trim();
    const pwd = document.getElementById("reg-password").value;
    const style = document.getElementById("reg-style").value;
    const color = document.getElementById("reg-color").value;

    if (!/^[a-zA-Z0-9_]{3,28}$/.test(username)) {
      setErr("Username must be 3-28 characters (letters, digits, underscore).");
      return;
    }
    if (pwd.length < 6) {
      setErr("Password must be at least 6 characters long.");
      return;
    }
    const users = readJson(KEYS.USERS, []);
    if (users.some((u) => u.username.toLowerCase() === username.toLowerCase() || u.email.toLowerCase() === email.toLowerCase())) {
      setErr("Username or email already exists.");
      return;
    }

    const newUser = {
      id: Date.now(),
      username,
      fullName,
      email,
      passwordHash: await hashPassword(pwd),
      preferredStyle: style,
      favoriteColor: color,
      createdAt: new Date().toISOString()
    };
    users.push(newUser);
    writeJson(KEYS.USERS, users);
    writeJson(KEYS.SESSION, { id: newUser.id });
    setErr("");
    enterDashboard(newUser);
  });
}

function showAuthScreen() {
  stopCamera();
  document.getElementById("auth-screen").classList.remove("hidden");
  document.getElementById("app-shell").classList.add("hidden");
}

function enterDashboard(user) {
  state.user = user;
  loadUserData();
  document.getElementById("auth-screen").classList.add("hidden");
  document.getElementById("app-shell").classList.remove("hidden");
  document.getElementById("sidebar-user-chip").textContent = user.fullName;

  if (!tryon3DViewer) tryon3DViewer = new Garment3DMeshViewer(document.getElementById("tryon-3d-canvas"));
  if (!cam3DViewer) cam3DViewer = new Garment3DMeshViewer(document.getElementById("cam-3d-canvas"));

  navigateTo("dashboard");
}

// ==================== MODULE 2: NAVIGATION & DASHBOARD ====================
const VIEW_TITLES = {
  dashboard: "Fashion Studio Dashboard",
  tryon: "3D AR Virtual Clothing Try-On",
  upload: "Photo Upload, Crop & Resize",
  camera: "Live 3D AR Camera",
  collection: "Clothing Collection",
  recommendations: "AI Outfit Recommendations",
  wardrobe: "My Virtual Wardrobe",
  saved: "Saved Outfits & Before/After",
  profile: "User Profile & Fit Summary"
};

function bindNavigationEvents() {
  const sidebar = document.getElementById("sidebar");
  const backdrop = document.getElementById("mobile-backdrop");
  const closeDrawer = () => {
    sidebar.classList.remove("open");
    backdrop.classList.remove("open");
  };

  document.getElementById("btn-menu-toggle").addEventListener("click", () => {
    sidebar.classList.toggle("open");
    backdrop.classList.toggle("open");
  });
  backdrop.addEventListener("click", closeDrawer);

  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      navigateTo(btn.dataset.view);
      closeDrawer();
    });
  });

  document.querySelectorAll("[data-nav]").forEach((el) => {
    el.addEventListener("click", () => {
      navigateTo(el.dataset.nav);
      closeDrawer();
    });
  });

  document.getElementById("btn-logout").addEventListener("click", logout);
}

function logout() {
  stopCamera();
  localStorage.removeItem(KEYS.SESSION);
  state.user = null;
  showAuthScreen();
}

function navigateTo(view) {
  if (view !== "camera") stopCamera();
  state.activeView = view;

  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.view === view));
  document.querySelectorAll(".view-pane").forEach((p) => p.classList.add("hidden"));
  document.getElementById("view-" + view)?.classList.remove("hidden");
  document.getElementById("topbar-title").textContent = VIEW_TITLES[view] || "FitMirror AR";
  document.getElementById("topbar-photo-pill").textContent = "Photo: " + state.activePhotoLabel;

  if (view === "dashboard") renderDashboardStats();
  if (view === "upload") redrawUploadCanvas();
  if (view === "tryon") onTryOnActivated();
  if (view === "camera") onCameraActivated();
  if (view === "collection") renderCollectionGrid();
  if (view === "recommendations") generateRecommendations();
  if (view === "wardrobe") renderWardrobeView();
  if (view === "saved") renderSavedOutfitsView();
  if (view === "profile") renderProfileView();
}

function renderDashboardStats() {
  loadUserData();
  document.getElementById("dash-welcome").textContent = `Welcome back, ${state.user.fullName}!`;
  document.getElementById("kpi-garments").textContent = state.clothing.length;
  document.getElementById("kpi-favs").textContent = state.clothing.filter((c) => c.favorite).length;
  document.getElementById("kpi-saved").textContent = state.savedOutfits.length;
  document.getElementById("kpi-combos").textContent = state.combos.length;
}

// ==================== MODULE 3: PHOTO UPLOAD, CROP & RESIZE ====================
let uploadWorkingCanvas = null;
let uploadDragStart = null;
let uploadDrawMetrics = { scale: 1, ox: 0, oy: 0 };

function bindUploadEvents() {
  const fileInput = document.getElementById("photo-file-input");
  const uploadCanvas = document.getElementById("upload-canvas");
  const dropzone = document.getElementById("upload-dropzone");

  fileInput.addEventListener("change", (e) => {
    if (e.target.files?.[0]) handlePhotoFile(e.target.files[0]);
  });

  dropzone.addEventListener("dragover", (e) => e.preventDefault());
  dropzone.addEventListener("drop", (e) => {
    e.preventDefault();
    if (e.dataTransfer.files?.[0]) handlePhotoFile(e.dataTransfer.files[0]);
  });

  document.getElementById("btn-load-sample").addEventListener("click", async () => {
    try {
      const img = await loadImage("./assets/images/sample_person.png");
      setUploadWorkingFromImage(img, "Studio Sample Portrait");
      setUploadStatus("Loaded bundled Studio Sample Portrait.", false);
    } catch (err) {
      setUploadStatus(err.message, true);
    }
  });

  document.getElementById("btn-apply-crop").addEventListener("click", () => {
    if (!uploadWorkingCanvas) return setUploadStatus("Upload a photo before cropping.", true);
    const x = Math.max(0, Math.min(uploadWorkingCanvas.width - 16, parseInt(document.getElementById("crop-x").value || 0, 10)));
    const y = Math.max(0, Math.min(uploadWorkingCanvas.height - 16, parseInt(document.getElementById("crop-y").value || 0, 10)));
    const w = Math.max(32, Math.min(uploadWorkingCanvas.width - x, parseInt(document.getElementById("crop-w").value || 100, 10)));
    const h = Math.max(32, Math.min(uploadWorkingCanvas.height - y, parseInt(document.getElementById("crop-h").value || 100, 10)));

    const c = document.createElement("canvas");
    c.width = w;
    c.height = h;
    c.getContext("2d").drawImage(uploadWorkingCanvas, x, y, w, h, 0, 0, w, h);
    setUploadWorkingCanvas(c, state.activePhotoLabel + " (Cropped)");
    setUploadStatus(`Cropped photo to ${w} × ${h} px.`, false);
  });

  document.getElementById("btn-apply-resize").addEventListener("click", () => {
    if (!uploadWorkingCanvas) return setUploadStatus("Upload a photo before resizing.", true);
    const rw = Math.max(64, Math.min(2400, parseInt(document.getElementById("resize-w").value || 640, 10)));
    const rh = Math.max(64, Math.min(2400, parseInt(document.getElementById("resize-h").value || 860, 10)));
    const c = document.createElement("canvas");
    c.width = rw;
    c.height = rh;
    c.getContext("2d").drawImage(uploadWorkingCanvas, 0, 0, rw, rh);
    setUploadWorkingCanvas(c, state.activePhotoLabel);
    setUploadStatus(`Resized photo to ${rw} × ${rh} px.`, false);
  });

  document.getElementById("btn-auto-norm").addEventListener("click", () => {
    if (!uploadWorkingCanvas) return setUploadStatus("Upload a photo first.", true);
    const norm = scaleCanvasMax(uploadWorkingCanvas, 900);
    setUploadWorkingCanvas(norm, state.activePhotoLabel);
    setUploadStatus(`Auto-normalized to ${norm.width} × ${norm.height} px.`, false);
  });

  document.getElementById("btn-send-to-tryon").addEventListener("click", () => {
    if (!uploadWorkingCanvas) return setUploadStatus("Please upload a photo or load the sample portrait first.", true);
    state.activePhotoCanvas = cloneCanvas(uploadWorkingCanvas);
    state.activePose = null;
    navigateTo("tryon");
  });

  // Pointer drag crop rectangle
  uploadCanvas.addEventListener("pointerdown", (e) => {
    if (!uploadWorkingCanvas) return;
    const rect = uploadCanvas.getBoundingClientRect();
    uploadDragStart = {
      x: ((e.clientX - rect.left) * uploadCanvas.width) / rect.width,
      y: ((e.clientY - rect.top) * uploadCanvas.height) / rect.height
    };
  });
  uploadCanvas.addEventListener("pointermove", (e) => {
    if (!uploadDragStart || !uploadWorkingCanvas) return;
    const rect = uploadCanvas.getBoundingClientRect();
    const curX = ((e.clientX - rect.left) * uploadCanvas.width) / rect.width;
    const curY = ((e.clientY - rect.top) * uploadCanvas.height) / rect.height;
    const x1 = Math.min(uploadDragStart.x, curX), y1 = Math.min(uploadDragStart.y, curY);
    const x2 = Math.max(uploadDragStart.x, curX), y2 = Math.max(uploadDragStart.y, curY);

    const { scale, ox, oy } = uploadDrawMetrics;
    const ix = Math.max(0, Math.min(uploadWorkingCanvas.width - 32, Math.round((x1 - ox) / scale)));
    const iy = Math.max(0, Math.min(uploadWorkingCanvas.height - 32, Math.round((y1 - oy) / scale)));
    const iw = Math.max(32, Math.min(uploadWorkingCanvas.width - ix, Math.round((x2 - x1) / scale)));
    const ih = Math.max(32, Math.min(uploadWorkingCanvas.height - iy, Math.round((y2 - y1) / scale)));

    document.getElementById("crop-x").value = ix;
    document.getElementById("crop-y").value = iy;
    document.getElementById("crop-w").value = iw;
    document.getElementById("crop-h").value = ih;
    redrawUploadCanvas();
  });
  window.addEventListener("pointerup", () => {
    uploadDragStart = null;
  });

  ["crop-x", "crop-y", "crop-w", "crop-h"].forEach((id) => {
    document.getElementById(id).addEventListener("input", redrawUploadCanvas);
  });
}

function handlePhotoFile(file) {
  const validExt = /\.(jpg|jpeg|png)$/i.test(file.name);
  if (!validExt || (file.type && !["image/jpeg", "image/png"].includes(file.type))) {
    setUploadStatus("Unsupported file. Only JPG, JPEG, and PNG photographs are allowed.", true);
    return;
  }
  const reader = new FileReader();
  reader.onload = async (ev) => {
    try {
      const img = await loadImage(ev.target.result);
      setUploadWorkingFromImage(img, file.name);
      setUploadStatus(`Validated & loaded '${file.name}' (${uploadWorkingCanvas.width} × ${uploadWorkingCanvas.height} px).`, false);
    } catch {
      setUploadStatus("Selected file could not be decoded as a valid image.", true);
    }
  };
  reader.readAsDataURL(file);
}

function setUploadWorkingFromImage(img, label) {
  const raw = document.createElement("canvas");
  raw.width = img.width;
  raw.height = img.height;
  raw.getContext("2d").drawImage(img, 0, 0);
  const norm = scaleCanvasMax(raw, 960);
  setUploadWorkingCanvas(norm, label);
}

function setUploadWorkingCanvas(canvas, label) {
  uploadWorkingCanvas = canvas;
  state.activePhotoCanvas = cloneCanvas(canvas);
  state.activePhotoLabel = label;
  state.activePose = null;

  document.getElementById("crop-x").value = 0;
  document.getElementById("crop-y").value = 0;
  document.getElementById("crop-w").value = canvas.width;
  document.getElementById("crop-h").value = canvas.height;
  document.getElementById("resize-w").value = canvas.width;
  document.getElementById("resize-h").value = canvas.height;
  document.getElementById("upload-meta").textContent = `Photo: ${label} | Resolution: ${canvas.width} × ${canvas.height} px`;
  document.getElementById("topbar-photo-pill").textContent = "Photo: " + label;
  redrawUploadCanvas();
}

function redrawUploadCanvas() {
  const canvas = document.getElementById("upload-canvas");
  const ctx = canvas.getContext("2d");
  ctx.fillStyle = "#eef2ff";
  ctx.fillRect(0, 0, canvas.width, canvas.height);

  if (!uploadWorkingCanvas) {
    ctx.strokeStyle = "#94a3b8";
    ctx.setLineDash([8, 6]);
    ctx.strokeRect(20, 20, canvas.width - 40, canvas.height - 40);
    ctx.setLineDash([]);
    ctx.fillStyle = "#475569";
    ctx.font = "14px Segoe UI, sans-serif";
    ctx.fillText("Drop JPG / PNG photo here or tap 'Choose Photo'", Math.max(30, canvas.width / 2 - 165), canvas.height / 2);
    return;
  }

  const scale = Math.min((canvas.width - 20) / uploadWorkingCanvas.width, (canvas.height - 20) / uploadWorkingCanvas.height);
  const dw = uploadWorkingCanvas.width * scale;
  const dh = uploadWorkingCanvas.height * scale;
  const ox = (canvas.width - dw) / 2;
  const oy = (canvas.height - dh) / 2;
  uploadDrawMetrics = { scale, ox, oy };

  ctx.drawImage(uploadWorkingCanvas, ox, oy, dw, dh);

  const rx = ox + (parseInt(document.getElementById("crop-x").value || 0, 10) * scale);
  const ry = oy + (parseInt(document.getElementById("crop-y").value || 0, 10) * scale);
  const rw = parseInt(document.getElementById("crop-w").value || 100, 10) * scale;
  const rh = parseInt(document.getElementById("crop-h").value || 100, 10) * scale;
  ctx.strokeStyle = "#ec4899";
  ctx.lineWidth = 2;
  ctx.setLineDash([6, 4]);
  ctx.strokeRect(rx, ry, rw, rh);
  ctx.setLineDash([]);
}

function setUploadStatus(msg, isError) {
  const el = document.getElementById("upload-status");
  el.textContent = msg;
  el.className = "banner " + (isError ? "error" : "info");
}

// ==================== MODULES 4 & 5: 3D VIRTUAL TRY-ON STUDIO ====================
function bindTryOnEvents() {
  document.getElementById("btn-detect-pose").addEventListener("click", detectActivePhotoPose);
  ["chk-landmarks", "chk-3d-mesh", "tryon-view-side", "adj-scale", "adj-depth", "adj-offy", "adj-offx", "adj-tilt", "adj-opacity"].forEach((id) => {
    document.getElementById(id).addEventListener("input", renderTryOnCanvas);
  });

  document.getElementById("tryon-zoom").addEventListener("input", (e) => {
    const c = document.getElementById("tryon-canvas");
    c.style.transform = `scale(${e.target.value})`;
    c.style.transformOrigin = "center center";
  });
  document.getElementById("btn-reset-zoom").addEventListener("click", () => {
    document.getElementById("tryon-zoom").value = 1;
    document.getElementById("tryon-canvas").style.transform = "scale(1)";
  });

  document.getElementById("btn-toggle-3d-viewer").addEventListener("click", async (e) => {
    const panel = document.getElementById("tryon-3d-panel");
    const active = panel.classList.toggle("hidden") === false;
    e.target.classList.toggle("active", active);
    if (active && state.activeTop) {
      const { frontImg, backImg } = await loadGarmentPair(state.activeTop);
      tryon3DViewer.setGarment(state.activeTop, frontImg, backImg);
      tryon3DViewer.setTuning({
        widthScale: parseFloat(document.getElementById("adj-scale").value),
        depthScale: parseFloat(document.getElementById("adj-depth").value)
      });
      tryon3DViewer.syncWithPose(state.activePose);
    }
  });
  document.getElementById("btn-tryon-flip-3d")?.addEventListener("click", () => tryon3DViewer?.flip180());
  document.getElementById("btn-tryon-reset-3d").addEventListener("click", () => tryon3DViewer?.reset());

  document.querySelectorAll("[data-tryon-gender]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.tryonGender = btn.dataset.tryonGender;
      document.querySelectorAll("[data-tryon-gender]").forEach((b) => b.classList.toggle("active", b === btn));
      renderTryOnGarmentGrid();
    });
  });

  document.querySelectorAll("[data-tryon-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.tryonCategory = btn.dataset.tryonCat;
      document.querySelectorAll("[data-tryon-cat]").forEach((b) => b.classList.toggle("active", b === btn));
      renderTryOnGarmentGrid();
    });
  });

  document.getElementById("btn-reset-fit").addEventListener("click", () => {
    document.getElementById("adj-scale").value = 1.0;
    document.getElementById("adj-depth").value = 1.05;
    document.getElementById("adj-offy").value = 0;
    document.getElementById("adj-offx").value = 0;
    document.getElementById("adj-tilt").value = 0;
    document.getElementById("adj-opacity").value = 1.0;
    state.activeTop = null;
    document.getElementById("tryon-active-garment").textContent = "Active: None";
    renderTryOnGarmentGrid();
    renderTryOnCanvas();
  });

  document.getElementById("btn-pin-a").addEventListener("click", async () => {
    if (!state.activePhotoCanvas) return;
    const clean = await renderTryOnOffscreen(false);
    state.pinnedA = {
      dataUrl: clean.toDataURL("image/png"),
      label: state.activeTop ? state.activeTop.name : "Original"
    };
    document.getElementById("tryon-status").textContent = `Pinned '${state.pinnedA.label}' as Outfit A. Choose another top & tap Compare A vs B.`;
  });

  document.getElementById("btn-compare-ab").addEventListener("click", (e) => {
    state.compareABMode = !state.compareABMode;
    if (state.compareABMode) {
      state.beforeAfterMode = false;
      document.getElementById("btn-before-after").classList.remove("active");
    }
    e.target.classList.toggle("active", state.compareABMode);
    renderTryOnCanvas();
  });

  document.getElementById("btn-before-after").addEventListener("click", (e) => {
    state.beforeAfterMode = !state.beforeAfterMode;
    if (state.beforeAfterMode) {
      state.compareABMode = false;
      document.getElementById("btn-compare-ab").classList.remove("active");
    }
    e.target.classList.toggle("active", state.beforeAfterMode);
    renderTryOnCanvas();
  });

  document.getElementById("btn-download-png").addEventListener("click", async () => {
    if (!state.activePhotoCanvas) return;
    const clean = await renderTryOnOffscreen(false);
    triggerPngDownload(clean.toDataURL("image/png"), "fitmirror_3d_tryon.png");
  });

  document.getElementById("btn-save-tryon").addEventListener("click", saveCurrentTryOnLook);
}

async function onTryOnActivated() {
  renderTryOnGarmentGrid();
  if (!state.activePhotoCanvas) {
    // Auto-load sample portrait cleanly on first visit so user sees instant try-on capability if desired,
    // or wait if user hasn't picked one yet.
    return;
  }
  if (!state.activePose) {
    await detectActivePhotoPose();
  } else {
    await renderTryOnCanvas();
  }
}

async function detectActivePhotoPose() {
  if (!state.activePhotoCanvas) {
    document.getElementById("tryon-status").textContent = "Upload a photo first.";
    return;
  }
  const pose = poseEngine.detectImage(state.activePhotoCanvas, state.activePhotoCanvas.width, state.activePhotoCanvas.height);
  state.activePose = pose;
  document.getElementById("tryon-telemetry").textContent =
    `Shoulder: ${Math.round(pose.shoulderWidthPx)}px | Torso: ${Math.round(pose.torsoHeightPx)}px | Tilt: ${pose.shoulderAngleDeg.toFixed(1)}° | 3D Yaw: ${pose.bodyYawDeg.toFixed(1)}° | ${pose.estimatedBodyBuild} (Size ${pose.recommendedSize})`;
  document.getElementById("tryon-details").textContent =
    `Engine: ${pose.detectionMethod} | L-Sh: (${Math.round(pose.leftShoulder.x)}, ${Math.round(pose.leftShoulder.y)}) | R-Sh: (${Math.round(pose.rightShoulder.x)}, ${Math.round(pose.rightShoulder.y)}) | Neck: (${Math.round(pose.neckPosition.x)}, ${Math.round(pose.neckPosition.y)})`;
  await renderTryOnCanvas();
}

function getTryOnOpts(showLandmarksOverride = null) {
  const viewSide = document.getElementById("tryon-view-side")?.value || "AUTO";
  return {
    scale: parseFloat(document.getElementById("adj-scale").value),
    depth: parseFloat(document.getElementById("adj-depth").value),
    offsetY: parseFloat(document.getElementById("adj-offy").value),
    offsetX: parseFloat(document.getElementById("adj-offx").value),
    tiltDeg: parseFloat(document.getElementById("adj-tilt").value),
    opacity: parseFloat(document.getElementById("adj-opacity").value),
    mode3D: document.getElementById("chk-3d-mesh").checked,
    isBack: resolveIsBack(viewSide, state.activePose),
    showLandmarks: showLandmarksOverride !== null ? showLandmarksOverride : document.getElementById("chk-landmarks").checked
  };
}

async function renderTryOnOffscreen(showLandmarks) {
  const out = document.createElement("canvas");
  out.width = state.activePhotoCanvas.width;
  out.height = state.activePhotoCanvas.height;
  const opts = getTryOnOpts(showLandmarks);
  let garmentImg = null;
  if (state.activeTop) {
    const { frontImg, backImg } = await loadGarmentPair(state.activeTop);
    garmentImg = opts.isBack ? backImg : frontImg;
  }
  renderOverlayOnCanvas(out, state.activePhotoCanvas, state.activePose, garmentImg, state.activeTop, opts);
  return out;
}

async function renderTryOnCanvas() {
  const canvas = document.getElementById("tryon-canvas");
  const ctx = canvas.getContext("2d");
  if (!state.activePhotoCanvas) {
    ctx.fillStyle = "#eef2ff";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.fillStyle = "#475569";
    ctx.font = "14px Segoe UI, sans-serif";
    ctx.fillText("Upload a photo or load Sample Portrait in 'Upload Photo'", 95, canvas.height / 2);
    return;
  }

  const single = await renderTryOnOffscreen(document.getElementById("chk-landmarks").checked);

  if (state.activeTop && tryon3DViewer && !document.getElementById("tryon-3d-panel").classList.contains("hidden")) {
    const { frontImg, backImg } = await loadGarmentPair(state.activeTop);
    tryon3DViewer.setGarment(state.activeTop, frontImg, backImg);
    tryon3DViewer.setTuning({
      widthScale: parseFloat(document.getElementById("adj-scale").value),
      depthScale: parseFloat(document.getElementById("adj-depth").value)
    });
    tryon3DViewer.syncWithPose(state.activePose);
  }

  if (state.beforeAfterMode) {
    drawSplitComparison(canvas, state.activePhotoCanvas, single, "Before (Original)", state.activeTop ? state.activeTop.name : "After");
  } else if (state.compareABMode && state.pinnedA) {
    const pinnedImg = await loadImage(state.pinnedA.dataUrl);
    drawSplitComparison(canvas, pinnedImg, single, "A: " + state.pinnedA.label, "B: " + (state.activeTop ? state.activeTop.name : "Current"));
  } else {
    canvas.width = single.width;
    canvas.height = single.height;
    ctx.drawImage(single, 0, 0);
  }
}

function drawSplitComparison(destCanvas, leftEl, rightEl, leftTitle, rightTitle) {
  const targetH = Math.max(leftEl.height, rightEl.height);
  const lw = Math.round(leftEl.width * (targetH / leftEl.height));
  const rw = Math.round(rightEl.width * (targetH / rightEl.height));
  const headerH = 36;
  const gap = 8;

  destCanvas.width = lw + rw + gap;
  destCanvas.height = targetH + headerH;
  const ctx = destCanvas.getContext("2d");
  ctx.fillStyle = "#f4f6fb";
  ctx.fillRect(0, 0, destCanvas.width, destCanvas.height);

  ctx.drawImage(leftEl, 0, headerH, lw, targetH);
  ctx.drawImage(rightEl, lw + gap, headerH, rw, targetH);

  ctx.fillStyle = "#0f172a";
  ctx.font = "bold 15px Segoe UI, sans-serif";
  ctx.fillText(leftTitle, 12, 24);
  ctx.fillStyle = "#db2777";
  ctx.fillText(rightTitle, lw + gap + 12, 24);
}

function renderTryOnGarmentGrid() {
  const grid = document.getElementById("tryon-garment-grid");
  grid.innerHTML = "";
  const items = state.clothing.filter((c) => {
    const g = c.gender || "MEN";
    const genderOk = state.tryonGender === "ALL" || g === state.tryonGender;
    const catOk = state.tryonCategory === "ALL" || c.type === state.tryonCategory;
    return genderOk && catOk;
  });
  if (items.length === 0) {
    grid.innerHTML = `<div class="muted" style="grid-column:1/-1;">No garments in this section yet.</div>`;
    return;
  }
  for (const item of items) {
    const card = document.createElement("div");
    card.className = "garment-card" + (state.activeTop?.id === item.id ? " selected" : "");
    const typeLabel = item.type === "TROUSERS" ? "Bottoms" : item.type === "DRESS" ? "Dress" : item.type;
    card.innerHTML = `
      <img class="garment-thumb" src="${item.src}" alt="${escapeHtml(item.name)}" />
      <div class="garment-name">${escapeHtml(item.name)}</div>
      <div class="garment-meta"><span class="color-dot" style="background:${item.colorHex}"></span>${item.gender || "MEN"} • ${typeLabel}</div>
      <button class="btn btn-secondary btn-sm" style="width:100%;" type="button">Try 3D</button>
    `;
    card.addEventListener("click", () => selectTryOnGarment(item));
    grid.appendChild(card);
  }
}

async function selectTryOnGarment(item) {
  state.activeTop = item;
  document.getElementById("tryon-active-garment").textContent = `Active: ${item.name} (${item.type} • ${item.occasion})`;
  renderTryOnGarmentGrid();
  if (state.activePhotoCanvas && !state.activePose) {
    await detectActivePhotoPose();
  } else {
    await renderTryOnCanvas();
  }
}

async function saveCurrentTryOnLook() {
  if (!state.activePhotoCanvas) {
    document.getElementById("tryon-status").textContent = "Upload a photo before saving.";
    return;
  }
  const defaultName = (state.activeTop ? state.activeTop.name : "Custom") + " 3D Look";
  const lookName = prompt("Save Virtual Try-On Look Name:", defaultName);
  if (!lookName) return;

  const cleanAfter = await renderTryOnOffscreen(false);
  const beforeUrl = scaleCanvasMax(state.activePhotoCanvas, 480).toDataURL("image/jpeg", 0.86);
  const afterUrl = scaleCanvasMax(cleanAfter, 480).toDataURL("image/png");

  const entry = {
    id: Date.now(),
    userId: state.user.id,
    outfitName: lookName.trim(),
    clothingName: state.activeTop ? state.activeTop.name : "Original",
    beforeUrl,
    afterUrl,
    shoulderWidthPx: state.activePose ? Math.round(state.activePose.shoulderWidthPx) : 0,
    torsoHeightPx: state.activePose ? Math.round(state.activePose.torsoHeightPx) : 0,
    recommendedSize: state.activePose ? state.activePose.recommendedSize : "M",
    createdAt: new Date().toLocaleString()
  };

  const all = readJson(KEYS.SAVED, []);
  all.unshift(entry);
  if (!writeJson(KEYS.SAVED, all)) {
    document.getElementById("tryon-status").textContent = "Browser storage full — deleted oldest or download PNG directly.";
    return;
  }
  loadUserData();
  triggerPngDownload(cleanAfter.toDataURL("image/png"), lookName.replace(/[^a-z0-9_-]+/gi, "_") + ".png");
  document.getElementById("tryon-status").textContent = `Saved '${entry.outfitName}' to Saved Outfits & downloaded PNG!`;
}

// ==================== MODULE 6: LIVE 3D CAMERA ====================
function bindCameraEvents() {
  document.getElementById("btn-cam-start").addEventListener("click", startCamera);
  document.getElementById("btn-cam-stop").addEventListener("click", stopCamera);
  document.getElementById("btn-cam-flip-3d")?.addEventListener("click", () => cam3DViewer?.flip180());
  document.getElementById("btn-cam-reset-3d").addEventListener("click", () => cam3DViewer?.reset());

  const syncCamTuning = () => {
    cam3DViewer?.setTuning({
      widthScale: parseFloat(document.getElementById("cam-scale").value),
      depthScale: parseFloat(document.getElementById("cam-depth").value)
    });
  };
  document.getElementById("cam-scale").addEventListener("input", syncCamTuning);
  document.getElementById("cam-depth").addEventListener("input", syncCamTuning);

  document.querySelectorAll("[data-cam-gender]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.camGender = btn.dataset.camGender;
      document.querySelectorAll("[data-cam-gender]").forEach((b) => b.classList.toggle("active", b === btn));
      refreshCameraGarmentSelect();
    });
  });
  document.getElementById("cam-cat-filter")?.addEventListener("change", (e) => {
    state.camCategory = e.target.value;
    refreshCameraGarmentSelect();
  });

  document.getElementById("cam-garment").addEventListener("change", async (e) => {
    const found = state.clothing.find((c) => String(c.id) === e.target.value);
    if (found && cam3DViewer) {
      const { frontImg, backImg } = await loadGarmentPair(found);
      cam3DViewer.setGarment(found, frontImg, backImg);
      syncCamTuning();
    }
  });
  document.getElementById("btn-cam-capture").addEventListener("click", () => {
    const video = document.getElementById("cam-video");
    if (!state.camRunning || !video.videoWidth) {
      document.getElementById("cam-status").textContent = "Start the camera first before capturing a snapshot.";
      return;
    }
    const snap = document.createElement("canvas");
    snap.width = video.videoWidth;
    snap.height = video.videoHeight;
    const sctx = snap.getContext("2d");
    if (document.getElementById("cam-chk-mirror").checked) {
      sctx.translate(snap.width, 0);
      sctx.scale(-1, 1);
    }
    sctx.drawImage(video, 0, 0);
    state.activePhotoCanvas = snap;
    state.activePhotoLabel = "Live Camera Snapshot";
    state.activePose = null;
    const selectedId = document.getElementById("cam-garment").value;
    state.activeTop = state.clothing.find((c) => String(c.id) === selectedId) || state.activeTop;
    stopCamera();
    navigateTo("tryon");
  });
}

async function refreshCameraGarmentSelect() {
  const sel = document.getElementById("cam-garment");
  const prev = sel.value;
  const items = state.clothing.filter((c) => {
    const g = c.gender || "MEN";
    const genderOk = state.camGender === "ALL" || g === state.camGender;
    const catOk = state.camCategory === "ALL"
      ? true
      : state.camCategory === "TOPS"
        ? (c.type === "TSHIRT" || c.type === "SHIRT" || c.type === "JACKET")
        : c.type === state.camCategory;
    return genderOk && catOk;
  });
  sel.innerHTML = items.map((c) => `<option value="${c.id}">${escapeHtml(c.name)} (${c.type === "TROUSERS" ? "Pants" : c.type})</option>`).join("");
  if (prev && items.some((t) => String(t.id) === prev)) sel.value = prev;
  else if (items[0]) sel.value = String(items[0].id);

  const chosen = items.find((t) => String(t.id) === sel.value);
  if (chosen && cam3DViewer) {
    const { frontImg, backImg } = await loadGarmentPair(chosen);
    cam3DViewer.setGarment(chosen, frontImg, backImg);
    cam3DViewer.setTuning({
      widthScale: parseFloat(document.getElementById("cam-scale").value),
      depthScale: parseFloat(document.getElementById("cam-depth").value)
    });
  }
}

async function onCameraActivated() {
  await refreshCameraGarmentSelect();
}

async function startCamera() {
  stopCamera();
  const statusEl = document.getElementById("cam-status");
  if (!navigator.mediaDevices?.getUserMedia) {
    statusEl.textContent = "Camera API requires HTTPS (works on Vercel URL) and a device with a camera.";
    statusEl.className = "banner error";
    return;
  }

  const facingMode = document.getElementById("cam-facing").value;
  try {
    const stream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode, width: { ideal: 640 }, height: { ideal: 480 } },
      audio: false
    });
    state.camStream = stream;
    state.camRunning = true;
    state.camLastPose = null;

    const video = document.getElementById("cam-video");
    video.srcObject = stream;
    await video.play();

    statusEl.textContent = `Live 3D AR Camera Active (${facingMode === "user" ? "Front" : "Rear"} Camera)`;
    statusEl.className = "banner info";

    const camCanvas = document.getElementById("cam-canvas");
    const scratchMirrored = document.createElement("canvas");

    const loop = async (ts) => {
      if (!state.camRunning) return;
      if (video.readyState >= 2 && video.videoWidth > 0) {
        camCanvas.width = video.videoWidth;
        camCanvas.height = video.videoHeight;
        scratchMirrored.width = video.videoWidth;
        scratchMirrored.height = video.videoHeight;

        const mirror = document.getElementById("cam-chk-mirror").checked;
        const mctx = scratchMirrored.getContext("2d");
        mctx.save();
        if (mirror) {
          mctx.translate(scratchMirrored.width, 0);
          mctx.scale(-1, 1);
        }
        mctx.drawImage(video, 0, 0);
        mctx.restore();

        state.camTick++;
        const detected = poseEngine.detectVideo(scratchMirrored, ts || performance.now(), scratchMirrored.width, scratchMirrored.height);
        state.camLastPose = smoothLandmarks(state.camLastPose, detected, 0.62);

        const viewSide = document.getElementById("cam-view-side")?.value || "AUTO";
        const isBack = resolveIsBack(viewSide, state.camLastPose);

        const selectedId = document.getElementById("cam-garment").value;
        const garment = state.clothing.find((c) => String(c.id) === selectedId);
        let garmentImg = null;
        if (garment && document.getElementById("cam-chk-ar").checked) {
          const { frontImg, backImg } = await loadGarmentPair(garment);
          garmentImg = isBack ? backImg : frontImg;
        }
        if (!state.camRunning) return;

        renderOverlayOnCanvas(camCanvas, scratchMirrored, state.camLastPose, garmentImg, garment, {
          scale: parseFloat(document.getElementById("cam-scale").value),
          depth: parseFloat(document.getElementById("cam-depth").value),
          mode3D: document.getElementById("cam-chk-3d").checked,
          showLandmarks: document.getElementById("cam-chk-pose").checked,
          isBack,
          opacity: 1.0,
          mirrorSource: false
        });

        if (state.camLastPose) {
          cam3DViewer?.syncWithPose(state.camLastPose);
          const sideLabel = isBack ? "BACK" : "FRONT";
          document.getElementById("cam-telemetry").textContent =
            `Live 3D Telemetry (${sideLabel}): Shoulder ${Math.round(state.camLastPose.shoulderWidthPx)}px | Yaw ${state.camLastPose.bodyYawDeg.toFixed(1)}° | Tilt ${state.camLastPose.shoulderAngleDeg.toFixed(1)}° | Size ${state.camLastPose.recommendedSize} [${state.camLastPose.detectionMethod}]`;
        }
      }
      state.camRafId = requestAnimationFrame(loop);
    };
    state.camRafId = requestAnimationFrame(loop);
  } catch (err) {
    statusEl.textContent = "Camera access denied or unavailable: " + err.message + ". You can still use Upload Photo Try-On.";
    statusEl.className = "banner error";
  }
}

function stopCamera() {
  state.camRunning = false;
  if (state.camRafId) {
    cancelAnimationFrame(state.camRafId);
    state.camRafId = null;
  }
  if (state.camStream) {
    state.camStream.getTracks().forEach((t) => t.stop());
    state.camStream = null;
  }
}

// ==================== MODULE 8: COLLECTION & WARDROBE ====================
function bindCollectionAndWardrobeEvents() {
  document.getElementById("col-search").addEventListener("input", renderCollectionGrid);
  document.querySelectorAll("[data-col-gender]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.colGender = btn.dataset.colGender;
      document.querySelectorAll("[data-col-gender]").forEach((b) => b.classList.toggle("active", b === btn));
      renderCollectionGrid();
    });
  });
  document.querySelectorAll("[data-col-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.colCategory = btn.dataset.colCat;
      document.querySelectorAll("[data-col-cat]").forEach((b) => b.classList.toggle("active", b === btn));
      renderCollectionGrid();
    });
  });

  document.getElementById("war-search").addEventListener("input", renderWardrobeView);
  document.querySelectorAll("[data-war-gender]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.warGender = btn.dataset.warGender;
      document.querySelectorAll("[data-war-gender]").forEach((b) => b.classList.toggle("active", b === btn));
      renderWardrobeView();
    });
  });
  document.querySelectorAll("[data-war-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.warCategory = btn.dataset.warCat;
      document.querySelectorAll("[data-war-cat]").forEach((b) => b.classList.toggle("active", b === btn));
      renderWardrobeView();
    });
  });

  document.getElementById("custom-clothing-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const file = document.getElementById("cust-file").files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = async (ev) => {
      try {
        const img = await loadImage(ev.target.result);
        const c = document.createElement("canvas");
        const scale = Math.min(1, 520 / Math.max(img.width, img.height));
        c.width = Math.round(img.width * scale);
        c.height = Math.round(img.height * scale);
        c.getContext("2d").drawImage(img, 0, 0, c.width, c.height);
        const dataUrl = c.toDataURL("image/png");

        const gType = document.getElementById("cust-type").value;
        const gGender = document.getElementById("cust-gender")?.value || (gType === "DRESS" ? "LADIES" : "MEN");
        const item = {
          id: Date.now(),
          name: document.getElementById("cust-name").value.trim(),
          type: gType,
          gender: gGender,
          sleeveType: gType === "TSHIRT" ? "HALF" : gType === "TROUSERS" ? "NONE" : "FULL",
          garmentLength: gType === "DRESS" ? "MIDI" : "STANDARD",
          colorName: document.getElementById("cust-color").value.trim(),
          colorHex: document.getElementById("cust-hex").value,
          style: "Custom",
          occasion: document.getElementById("cust-occasion").value,
          src: dataUrl,
          collarRatio: 0.11,
          shoulderSpanRatio: gType === "DRESS" ? 0.46 : 0.53,
          fitDefault: 1.0,
          favorite: false,
          custom: true,
          ownerId: state.user.id
        };
        const all = readJson(KEYS.CLOTHING, DEFAULT_CATALOG);
        all.push(item);
        writeJson(KEYS.CLOTHING, all);
        loadUserData();
        e.target.reset();
        const st = document.getElementById("war-status");
        st.textContent = `Added '${item.name}' to your Wardrobe!`;
        st.classList.remove("hidden");
        renderWardrobeView();
      } catch {
        alert("Could not process garment image.");
      }
    };
    reader.readAsDataURL(file);
  });

  document.getElementById("combo-form").addEventListener("submit", (e) => {
    e.preventDefault();
    const topId = parseInt(document.getElementById("combo-top").value, 10);
    const botId = parseInt(document.getElementById("combo-bottom").value, 10);
    const outId = parseInt(document.getElementById("combo-outer").value || "0", 10);
    const top = state.clothing.find((c) => c.id === topId);
    const bottom = state.clothing.find((c) => c.id === botId);
    const outer = state.clothing.find((c) => c.id === outId);
    if (!top) return;

    const name = document.getElementById("combo-name").value.trim() || `${top.name} + ${bottom ? bottom.colorName : "Look"}`;
    const allCombos = readJson(KEYS.COMBOS, []);
    allCombos.unshift({
      id: Date.now(),
      userId: state.user.id,
      name,
      topId: top.id,
      topName: top.name,
      bottomName: bottom ? bottom.name : "",
      outerName: outer ? outer.name : ""
    });
    writeJson(KEYS.COMBOS, allCombos);
    loadUserData();
    document.getElementById("combo-name").value = "";
    renderWardrobeCombos();
  });
}

function filterClothing(gender, cat, q) {
  const query = (q || "").trim().toLowerCase();
  return state.clothing.filter((item) => {
    const g = item.gender || "MEN";
    const genderOk = gender === "ALL" || g === gender;
    if (!genderOk) return false;
    const catOk = cat === "ALL" ? true : cat === "FAVORITES" ? item.favorite : item.type === cat;
    if (!catOk) return false;
    if (!query) return true;
    return [item.name, item.type, item.gender, item.colorName, item.style, item.occasion].some((s) => (s || "").toLowerCase().includes(query));
  });
}

function renderCollectionGrid() {
  const list = filterClothing(state.colGender, state.colCategory, document.getElementById("col-search").value);
  renderCatalogCards(document.getElementById("col-grid"), list, false);
}

function renderWardrobeView() {
  const list = filterClothing(state.warGender, state.warCategory, document.getElementById("war-search").value);
  renderCatalogCards(document.getElementById("war-grid"), list, true);

  const tops = state.clothing.filter((c) => c.type !== "TROUSERS" && c.type !== "DRESS");
  const bots = state.clothing.filter((c) => c.type === "TROUSERS");
  const jackets = state.clothing.filter((c) => c.type === "JACKET");
  document.getElementById("combo-top").innerHTML = tops.map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join("");
  document.getElementById("combo-bottom").innerHTML = bots.map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join("");
  document.getElementById("combo-outer").innerHTML = `<option value="">(Optional Jacket: None)</option>` +
    jackets.map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join("");

  renderWardrobeCombos();
}

function renderCatalogCards(container, list, allowRemove) {
  container.innerHTML = "";
  if (list.length === 0) {
    container.innerHTML = `<div class="muted">No garments matched your filter/search.</div>`;
    return;
  }
  for (const item of list) {
    const card = document.createElement("div");
    card.className = "garment-card";
    card.innerHTML = `
      <img class="garment-thumb" src="${item.src}" alt="${escapeHtml(item.name)}" />
      <div class="garment-name">${escapeHtml(item.name)}</div>
      <div class="garment-meta"><span class="color-dot" style="background:${item.colorHex}"></span>${item.gender || "MEN"} • ${item.type === "TROUSERS" ? "Pants" : item.type === "DRESS" ? "Dress" : item.type} • ${item.occasion}</div>
      <div class="toolbar" style="justify-content:center;">
        <button class="btn btn-primary btn-sm btn-try" type="button">Try in AR</button>
        <button class="btn btn-secondary btn-sm btn-fav" type="button">${item.favorite ? "★" : "☆"}</button>
        ${allowRemove && item.custom ? `<button class="btn btn-danger btn-sm btn-del" type="button">Remove</button>` : ""}
      </div>
    `;
    card.querySelector(".btn-try")?.addEventListener("click", () => {
      state.activeTop = item;
      navigateTo("tryon");
    });
    card.querySelector(".btn-fav").addEventListener("click", () => {
      const all = readJson(KEYS.CLOTHING, DEFAULT_CATALOG);
      const target = all.find((c) => c.id === item.id);
      if (target) {
        target.favorite = !target.favorite;
        writeJson(KEYS.CLOTHING, all);
        loadUserData();
        renderCollectionGrid();
        renderWardrobeView();
      }
    });
    card.querySelector(".btn-del")?.addEventListener("click", () => {
      const all = readJson(KEYS.CLOTHING, DEFAULT_CATALOG).filter((c) => c.id !== item.id);
      writeJson(KEYS.CLOTHING, all);
      loadUserData();
      renderWardrobeView();
    });
    container.appendChild(card);
  }
}

function renderWardrobeCombos() {
  const listEl = document.getElementById("combo-list");
  listEl.innerHTML = "";
  if (state.combos.length === 0) {
    listEl.innerHTML = `<div class="muted">No saved combinations yet.</div>`;
    return;
  }
  for (const combo of state.combos) {
    const row = document.createElement("div");
    row.className = "subpanel";
    row.style.display = "flex";
    row.style.justifyContent = "space-between";
    row.style.alignItems = "center";
    row.style.gap = "8px";
    row.innerHTML = `
      <div>
        <strong>★ ${escapeHtml(combo.name)}</strong>
        <div class="muted">${escapeHtml(combo.topName)}${combo.bottomName ? " + " + escapeHtml(combo.bottomName) : ""}</div>
      </div>
      <div class="toolbar">
        <button class="btn btn-secondary btn-sm btn-try-c" type="button">Try</button>
        <button class="btn btn-danger btn-sm btn-del-c" type="button">✕</button>
      </div>
    `;
    row.querySelector(".btn-try-c").addEventListener("click", () => {
      const top = state.clothing.find((c) => c.id === combo.topId);
      if (top) {
        state.activeTop = top;
        navigateTo("tryon");
      }
    });
    row.querySelector(".btn-del-c").addEventListener("click", () => {
      const remaining = readJson(KEYS.COMBOS, []).filter((x) => x.id !== combo.id);
      writeJson(KEYS.COMBOS, remaining);
      loadUserData();
      renderWardrobeCombos();
    });
    listEl.appendChild(row);
  }
}

// ==================== MODULE 7: AI OUTFIT RECOMMENDATIONS ====================
function bindRecommendationEvents() {
  document.getElementById("btn-gen-recs").addEventListener("click", generateRecommendations);
}

function hexToHsv(hex) {
  const clean = (hex || "#334155").replace("#", "");
  const r = parseInt(clean.substring(0, 2), 16) / 255;
  const g = parseInt(clean.substring(2, 4), 16) / 255;
  const b = parseInt(clean.substring(4, 6), 16) / 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b);
  const d = max - min;
  let h = 0;
  if (d !== 0) {
    if (max === r) h = ((g - b) / d) % 6;
    else if (max === g) h = (b - r) / d + 2;
    else h = (r - g) / d + 4;
    h *= 60;
    if (h < 0) h += 360;
  }
  const s = max === 0 ? 0 : d / max;
  return [h, s, max];
}

function isNeutralHsv([h, s, v]) {
  return s < 0.24 || v < 0.24 || (h >= 205 && h <= 245 && v < 0.58);
}

function generateRecommendations() {
  const occasion = document.getElementById("rec-occasion").value;
  const prefColor = document.getElementById("rec-color").value;
  const prefStyle = document.getElementById("rec-style").value;
  const useBody = document.getElementById("rec-use-body").checked && state.activePose;

  const tops = state.clothing.filter((c) => c.type !== "TROUSERS" && c.type !== "DRESS");
  const bottoms = state.clothing.filter((c) => c.type === "TROUSERS");
  const jackets = state.clothing.filter((c) => c.type === "JACKET");
  const pairs = [];

  for (const top of tops) {
    for (const bot of bottoms) {
      const th = hexToHsv(top.colorHex);
      const bh = hexToHsv(bot.colorHex);
      const topN = isNeutralHsv(th), botN = isNeutralHsv(bh);
      let hDiff = Math.abs(th[0] - bh[0]);
      if (hDiff > 180) hDiff = 360 - hDiff;
      const vDiff = Math.abs(th[2] - bh[2]);

      let colorScore = 28, harmonyType = "Experimental Contrast", colorNote = "Distinct hues; keep accessories minimal.";
      if (topN && botN) {
        colorScore = vDiff >= 0.28 ? 40 : 34;
        harmonyType = vDiff >= 0.28 ? "High-Contrast Neutral" : "Monochrome Neutral";
        colorNote = `Clean tonal balance between ${top.colorName} and ${bot.colorName}.`;
      } else if (topN || botN) {
        colorScore = 41;
        harmonyType = "Balanced Accent + Neutral";
        colorNote = `The neutral anchor lets ${topN ? bot.colorName : top.colorName} pop effortlessly.`;
      } else if (hDiff >= 145 && hDiff <= 215) {
        colorScore = 39;
        harmonyType = "Complementary Contrast";
        colorNote = "Opposing hue contrast creates bold, balanced energy.";
      } else if (hDiff <= 45 && vDiff >= 0.2) {
        colorScore = 37;
        harmonyType = "Analogous Tonal";
        colorNote = "Adjacent shades create a cohesive, refined palette.";
      }

      let occScore = 12;
      if (top.occasion === occasion) occScore += 10;
      else if (occasion === "Formal" && top.type === "TSHIRT") occScore -= 2;
      else occScore += 4;
      occScore += bot.occasion === occasion ? 8 : 3;
      if (occasion === "Formal" && (top.type === "SHIRT" || top.type === "JACKET")) occScore += 2;

      let prefScore = 8;
      if (prefColor !== "Any") {
        if (top.colorName.toLowerCase().includes(prefColor.toLowerCase()) || bot.colorName.toLowerCase().includes(prefColor.toLowerCase())) prefScore += 6;
      } else prefScore += 3;
      if (prefStyle !== "Any") {
        if (top.style.toLowerCase().includes(prefStyle.toLowerCase()) || bot.style.toLowerCase().includes(prefStyle.toLowerCase())) prefScore += 4;
      } else prefScore += 2;

      const bodyScore = useBody ? 9.0 : 7.5;
      const score = Math.max(52, Math.min(99, Math.round(colorScore + occScore + prefScore + bodyScore)));
      const layer = top.type !== "JACKET" ? jackets.find((j) => j.occasion === occasion) : null;

      const reason = `Pairs ${top.name} (${top.colorName}) with ${bot.name} (${bot.colorName}) using ${harmonyType.toLowerCase()} harmony. ${colorNote} ` +
        (useBody ? `Tailored for your detected ${useBody.estimatedBodyBuild} build (Size ${useBody.recommendedSize}).` : `Balanced for ${occasion} styling.`);

      const tip = occasion === "Formal"
        ? "Tuck cleanly and finish with leather loafers or Derby shoes."
        : occasion === "Party"
          ? "Add minimalist watch/accessories and crisp boots or clean sneakers."
          : "Pair with clean low-top sneakers for effortless daily wear.";

      pairs.push({ top, bot, layer, score, harmonyType, reason, tip });
    }
  }

  pairs.sort((a, b) => b.score - a.score);
  const topPairs = pairs.slice(0, 8);

  document.getElementById("rec-status").textContent =
    `Generated ${topPairs.length} ranked ${occasion} pairings.` +
    (useBody ? ` Body Fit Active: ${useBody.estimatedBodyBuild} (Size ${useBody.recommendedSize})` : "");

  const listEl = document.getElementById("rec-list");
  listEl.innerHTML = "";
  topPairs.forEach((rec, i) => {
    const card = document.createElement("div");
    card.className = "rec-card";
    card.innerHTML = `
      <div class="rec-thumbs">
        <img src="${rec.top.src}" alt="${escapeHtml(rec.top.name)}" />
        <strong>+</strong>
        <img src="${rec.bot.src}" alt="${escapeHtml(rec.bot.name)}" />
      </div>
      <div class="stack-sm">
        <div class="toolbar">
          <span class="pill-accent">#${i + 1} • ${rec.score}% Match</span>
          <span class="pill-subtle">${rec.harmonyType}</span>
          <strong>${escapeHtml(rec.top.name)} + ${escapeHtml(rec.bot.name)}</strong>
        </div>
        <div class="toolbar">
          <span class="color-dot" style="background:${rec.top.colorHex}"></span>
          <span class="color-dot" style="background:${rec.bot.colorHex}"></span>
          <span class="muted">${rec.top.colorName} &amp; ${rec.bot.colorName}</span>
          <div class="progress-track"><div class="progress-fill" style="width:${rec.score}%"></div></div>
        </div>
        <div style="font-size:0.86rem;"><strong>Why Recommended:</strong> ${escapeHtml(rec.reason)}</div>
        <div class="muted"><strong>Style Tip:</strong> ${escapeHtml(rec.tip)}${rec.layer ? " Optional layer: " + escapeHtml(rec.layer.name) + "." : ""}</div>
      </div>
      <div class="stack-sm">
        <button class="btn btn-pink btn-sm btn-rec-try" type="button">Try Top in AR</button>
        <button class="btn btn-secondary btn-sm btn-rec-save" type="button">Save Look</button>
      </div>
    `;
    card.querySelector(".btn-rec-try").addEventListener("click", () => {
      state.activeTop = rec.top;
      navigateTo("tryon");
    });
    card.querySelector(".btn-rec-save").addEventListener("click", (e) => {
      const combos = readJson(KEYS.COMBOS, []);
      combos.unshift({
        id: Date.now(),
        userId: state.user.id,
        name: `${occasion}: ${rec.top.name}`,
        topId: rec.top.id,
        topName: rec.top.name,
        bottomName: rec.bot.name,
        outerName: rec.layer ? rec.layer.name : ""
      });
      writeJson(KEYS.COMBOS, combos);
      loadUserData();
      e.target.textContent = "Saved ✓";
      e.target.disabled = true;
    });
    listEl.appendChild(card);
  });
}

// ==================== MODULE 9: SAVED OUTFITS & PROFILE ====================
function bindSavedAndProfileEvents() {
  document.getElementById("btn-compare-saved").addEventListener("click", () => {
    const idA = parseInt(document.getElementById("cmp-a").value, 10);
    const idB = parseInt(document.getElementById("cmp-b").value, 10);
    const a = state.savedOutfits.find((s) => s.id === idA);
    const b = state.savedOutfits.find((s) => s.id === idB);
    if (!a || !b) {
      document.getElementById("saved-status").textContent = "Save at least two outfits to compare them side by side.";
      return;
    }
    document.getElementById("cmp-left-title").textContent = "Outfit A: " + a.outfitName;
    document.getElementById("cmp-right-title").textContent = "Outfit B: " + b.outfitName;
    document.getElementById("cmp-left-img").src = a.afterUrl;
    document.getElementById("cmp-right-img").src = b.afterUrl;
    document.getElementById("saved-status").textContent = `Comparing '${a.outfitName}' vs '${b.outfitName}'.`;
  });

  document.getElementById("btn-save-profile").addEventListener("click", () => {
    const style = document.getElementById("prof-style").value;
    const color = document.getElementById("prof-color").value;
    const users = readJson(KEYS.USERS, []);
    const target = users.find((u) => u.id === state.user.id);
    if (target) {
      target.preferredStyle = style;
      target.favoriteColor = color;
      writeJson(KEYS.USERS, users);
      state.user = target;
      const st = document.getElementById("prof-status");
      st.textContent = "Saved preferences!";
      st.classList.remove("hidden");
    }
  });

  document.getElementById("btn-profile-logout").addEventListener("click", logout);
}

function renderSavedOutfitsView() {
  loadUserData();
  const listEl = document.getElementById("saved-list");
  const cmpA = document.getElementById("cmp-a");
  const cmpB = document.getElementById("cmp-b");
  listEl.innerHTML = "";
  cmpA.innerHTML = "";
  cmpB.innerHTML = "";

  if (state.savedOutfits.length === 0) {
    listEl.innerHTML = `<div class="muted">No saved outfits yet. Try on a garment in Virtual Try-On and tap 'Save Outfit'.</div>`;
    return;
  }

  const showBeforeAfter = (saved) => {
    document.getElementById("cmp-left-title").textContent = "Before (Original Photo)";
    document.getElementById("cmp-right-title").textContent = "After (" + saved.outfitName + ")";
    document.getElementById("cmp-left-img").src = saved.beforeUrl;
    document.getElementById("cmp-right-img").src = saved.afterUrl;
    document.getElementById("saved-status").textContent = `Showing Before & After for '${saved.outfitName}' (${saved.clothingName}).`;
  };

  for (const s of state.savedOutfits) {
    cmpA.innerHTML += `<option value="${s.id}">${escapeHtml(s.outfitName)}</option>`;
    cmpB.innerHTML += `<option value="${s.id}">${escapeHtml(s.outfitName)}</option>`;

    const item = document.createElement("div");
    item.className = "saved-item";
    item.innerHTML = `
      <img src="${s.afterUrl}" alt="${escapeHtml(s.outfitName)}" />
      <div class="stack-sm" style="flex:1; min-width:0;">
        <strong style="font-size:0.86rem;">${escapeHtml(s.outfitName)}</strong>
        <div class="muted">${escapeHtml(s.clothingName)} • Size ${s.recommendedSize}</div>
        <div class="toolbar">
          <button class="btn btn-primary btn-sm btn-ba" type="button">Before/After</button>
          <button class="btn btn-secondary btn-sm btn-dl" type="button">PNG</button>
          <button class="btn btn-danger btn-sm btn-del" type="button">Delete</button>
        </div>
      </div>
    `;
    item.querySelector(".btn-ba").addEventListener("click", () => showBeforeAfter(s));
    item.querySelector(".btn-dl").addEventListener("click", () => triggerPngDownload(s.afterUrl, s.outfitName.replace(/[^a-z0-9_-]+/gi, "_") + ".png"));
    item.querySelector(".btn-del").addEventListener("click", () => {
      const rem = readJson(KEYS.SAVED, []).filter((x) => x.id !== s.id);
      writeJson(KEYS.SAVED, rem);
      renderSavedOutfitsView();
    });
    listEl.appendChild(item);
  }

  showBeforeAfter(state.savedOutfits[0]);
  if (state.savedOutfits.length > 1) cmpB.value = String(state.savedOutfits[1].id);
}

function renderProfileView() {
  const u = state.user;
  document.getElementById("profile-info").innerHTML = `
    <div><strong>Full Name:</strong> ${escapeHtml(u.fullName)}</div>
    <div><strong>Username:</strong> @${escapeHtml(u.username)}</div>
    <div><strong>Email:</strong> ${escapeHtml(u.email)}</div>
    <div><strong>Saved Looks:</strong> ${state.savedOutfits.length} | <strong>Saved Combos:</strong> ${state.combos.length}</div>
  `;
  document.getElementById("prof-style").value = u.preferredStyle || "Casual";
  document.getElementById("prof-color").value = u.favoriteColor || "Navy";
  document.getElementById("prof-body-summary").textContent = state.activePose
    ? `Active Body Scan: Shoulder ${Math.round(state.activePose.shoulderWidthPx)}px | Torso ${Math.round(state.activePose.torsoHeightPx)}px | ${state.activePose.estimatedBodyBuild} (Size ${state.activePose.recommendedSize})`
    : "No body scan active in current session.";
}

// ==================== HELPERS ====================
function cloneCanvas(src) {
  const c = document.createElement("canvas");
  c.width = src.width;
  c.height = src.height;
  c.getContext("2d").drawImage(src, 0, 0);
  return c;
}

function scaleCanvasMax(src, maxDim) {
  const maxSide = Math.max(src.width, src.height);
  if (maxSide <= maxDim) return cloneCanvas(src);
  const r = maxDim / maxSide;
  const c = document.createElement("canvas");
  c.width = Math.round(src.width * r);
  c.height = Math.round(src.height * r);
  c.getContext("2d").drawImage(src, 0, 0, c.width, c.height);
  return c;
}

function triggerPngDownload(dataUrl, filename) {
  const a = document.createElement("a");
  a.href = dataUrl;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
}

function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

boot();
