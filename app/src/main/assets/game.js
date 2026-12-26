(() => {
    "use strict";

    // =========================================================================
    //  Persian Runner 3D — v3.0 Afarideh Edition (دونده پارسی — نسخه آفریده)
    //  Created by Amirhossein Afarideh | 100% Offline Three.js r147
    // =========================================================================

    const LANES = [-2.55, 0, 2.55];
    const TRACK_WIDTH = 9.6;
    const SEGMENT_LEN = 26;
    const SEGMENT_COUNT = 8;

    const QUALITY_PRESETS = {
        smooth:   { maxDpr: 1.2,  minDprFloor: 0.95, shadowSize: 0, shadows: false, fogNear: 75, fogFar: 290, dustRate: 0.11,  embers: 36 },
        balanced: { maxDpr: 1.35, minDprFloor: 1.05, shadowSize: 0, shadows: false, fogNear: 80, fogFar: 300, dustRate: 0.08,  embers: 48 },
        ultra:    { maxDpr: 1.5,  minDprFloor: 1.15, shadowSize: 0, shadows: false, fogNear: 85, fogFar: 315, dustRate: 0.055, embers: 68 }
    };
    let dynamicDprScale = 1.0;
    let govTimer = 0;
    let govFrames = 0;
    let govLowStreak = 0;
    let thermalTimer = 0;

    const DIFFICULTY_PRESETS = {
        easy: { label: "راحت", baseSpeed: 26, topSpeed: 48, ramp: 0.40, trainChance: 0.24, scoreMult: 1.0, waveMin: 24.5, waveBase: 32.0 },
        hard: { label: "سخت",  baseSpeed: 35, topSpeed: 68, ramp: 0.62, trainChance: 0.48, scoreMult: 1.8, waveMin: 20.5, waveBase: 28.5 }
    };

    const POWERUP_DURATIONS = { magnet: 9.0, shield: 12.0, double: 10.0 };

    const CYRUS_QUOTES = [
        "بزرگ‌ترین افتخار من آن است که هرگز برده‌ای نداشته‌ام.",
        "آزادی و دادگری پایه جاودانگی یک ملت است.",
        "بهترین سرمایه انسان، اندیشه نیک و کردار راست است.",
        "فرمانروایی بر دل‌ها از فرمانروایی بر سرزمین‌ها برتر است.",
        "هیچ‌گاه برای نیکی کردن و بخشش دیر نیست."
    ];

    // DOM Elements
    const canvas = document.getElementById("game-canvas");
    const speedCanvas = document.getElementById("speed-overlay");
    const speedCtx = speedCanvas.getContext("2d");

    const introScreen = document.getElementById("screen-intro");
    const introQuoteEl = document.getElementById("intro-quote");
    const btnSkipIntro = document.getElementById("btn-skip-intro");
    const loadingBar = document.getElementById("loading-bar");
    const loadingPct = document.getElementById("loading-pct");

    const startScreen = document.getElementById("screen-start");
    const startQuoteEl = document.getElementById("start-quote");
    const pauseScreen = document.getElementById("screen-pause");
    const gameOverScreen = document.getElementById("screen-gameover");

    const hudEl = document.getElementById("hud");
    const hudScoreEl = document.getElementById("hud-score");
    const hudBestEl = document.getElementById("hud-best");
    const hudCoinsEl = document.getElementById("hud-coins");
    const hudDiffPill = document.getElementById("hud-diff-pill");
    const hudDiffText = document.getElementById("hud-diff-text");
    const comboPillEl = document.getElementById("combo-pill");
    const hudComboEl = document.getElementById("hud-combo");
    const trainWarningEl = document.getElementById("train-warning");
    const fpsBadgeEl = document.getElementById("fps-badge");
    const hitVignetteEl = document.getElementById("hit-vignette");

    const puMagnetEl = document.getElementById("pu-magnet");
    const puMagnetFill = document.getElementById("pu-magnet-fill");
    const puShieldEl = document.getElementById("pu-shield");
    const puShieldFill = document.getElementById("pu-shield-fill");
    const puDoubleEl = document.getElementById("pu-double");
    const puDoubleFill = document.getElementById("pu-double-fill");

    const startBestEl = document.getElementById("start-best");
    const startTotalCoinsEl = document.getElementById("start-total-coins");
    const goScoreEl = document.getElementById("go-score");
    const goBestEl = document.getElementById("go-best");
    const goCoinsEl = document.getElementById("go-coins");
    const goBadgeEl = document.getElementById("gameover-badge");

    const btnStart = document.getElementById("btn-start");
    const btnPause = document.getElementById("btn-pause");
    const btnMute = document.getElementById("btn-mute");
    const iconSoundOn = document.getElementById("icon-sound-on");
    const iconSoundOff = document.getElementById("icon-sound-off");
    const btnFpsToggle = document.getElementById("btn-fps-toggle");
    const btnResume = document.getElementById("btn-resume");
    const btnPauseHome = document.getElementById("btn-pause-home");
    const btnRestart = document.getElementById("btn-restart");
    const btnHome = document.getElementById("btn-home");
    const qualityBtns = Array.from(document.querySelectorAll(".quality-btn"));
    const diffBtns = Array.from(document.querySelectorAll(".diff-btn"));

    const PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹";
    function toFa(n) {
        return String(Math.floor(Math.max(0, n))).replace(/\d/g, (d) => PERSIAN_DIGITS[Number(d)]);
    }

    // Rotate Cyrus the Great quotes
    let quoteIdx = Math.floor(Math.random() * CYRUS_QUOTES.length);
    function updateQuotes() {
        const q = CYRUS_QUOTES[quoteIdx % CYRUS_QUOTES.length];
        introQuoteEl.innerHTML = `«${q}»<cite>— کوروش کبیر</cite>`;
        startQuoteEl.textContent = `«${q}» — کوروش کبیر`;
    }
    updateQuotes();

    // Android Bridge
    const bridge = window.PersianRunnerBridge || null;

    function loadBestScore() {
        let local = parseInt(localStorage.getItem("pr3d_best") || "0", 10) || 0;
        if (bridge && typeof bridge.getBestScore === "function") {
            try {
                const nb = bridge.getBestScore();
                if (nb > local) local = nb;
            } catch (_) {}
        }
        return local;
    }

    function saveBestScore(val) {
        localStorage.setItem("pr3d_best", String(val));
        if (bridge && typeof bridge.saveBestScore === "function") {
            try { bridge.saveBestScore(val); } catch (_) {}
        }
    }

    function loadTotalCoins() {
        let local = parseInt(localStorage.getItem("pr3d_total_coins") || "0", 10) || 0;
        if (bridge && typeof bridge.getTotalCoins === "function") {
            try {
                const nc = bridge.getTotalCoins();
                if (nc > local) local = nc;
            } catch (_) {}
        }
        return local;
    }

    function addTotalCoins(count) {
        if (count <= 0) return;
        const next = loadTotalCoins() + count;
        localStorage.setItem("pr3d_total_coins", String(next));
        if (bridge && typeof bridge.addCoins === "function") {
            try { bridge.addCoins(count); } catch (_) {}
        }
    }

    function loadQuality() {
        let q = localStorage.getItem("pr3d_v4_quality") || "smooth";
        if (bridge && typeof bridge.getQualityPreset === "function") {
            try {
                const nq = bridge.getQualityPreset();
                if (QUALITY_PRESETS[nq]) q = nq;
            } catch (_) {}
        }
        return QUALITY_PRESETS[q] ? q : "smooth";
    }

    function saveQuality(q) {
        localStorage.setItem("pr3d_v4_quality", q);
        if (bridge && typeof bridge.saveQualityPreset === "function") {
            try { bridge.saveQualityPreset(q); } catch (_) {}
        }
    }

    // =========================================================================
    //  Offline Audio Pack + Afarideh Intro Voiceover (Fanfare + Android TTS)
    // =========================================================================
    let isMuted = localStorage.getItem("pr3d_muted") === "1";

    const introAudio = new Audio("audio/intro_voice.mp3");
    introAudio.volume = 0.65;

    const bgMusic = new Audio("audio/bg_persian_loop.mp3");
    bgMusic.loop = true;
    bgMusic.volume = 0.4;

    const sfxMap = {
        coin: "audio/coin_pickup.mp3",
        footstep: "audio/footstep_stone.mp3",
        jump: "audio/jump_whoosh.mp3",
        slide: "audio/slide_scrape.mp3",
        lane: "audio/lane_swoosh.mp3",
        powerup: "audio/powerup_pickup.mp3",
        crash: "audio/crash_impact.mp3"
    };

    const sfxPools = {};
    Object.keys(sfxMap).forEach((k) => {
        sfxPools[k] = [];
        for (let i = 0; i < 3; i++) {
            const a = new Audio(sfxMap[k]);
            a.preload = "auto";
            sfxPools[k].push(a);
        }
    });

    function playSfx(key, volume = 0.7, rate = 1.0) {
        if (isMuted) return;
        const pool = sfxPools[key];
        if (!pool) return;
        const a = pool.find((el) => el.paused || el.ended) || pool[0];
        try {
            a.currentTime = 0;
            a.volume = Math.min(1, Math.max(0, volume));
            a.playbackRate = rate;
            a.play().catch(() => {});
        } catch (_) {}
    }

    function syncMuteUi() {
        iconSoundOn.classList.toggle("hidden", isMuted);
        iconSoundOff.classList.toggle("hidden", !isMuted);
        bgMusic.muted = isMuted;
        introAudio.muted = isMuted;
        if (isMuted) bgMusic.pause();
        else if (state === "playing") bgMusic.play().catch(() => {});
    }

    function startBgMusic() {
        if (isMuted) return;
        bgMusic.muted = false;
        bgMusic.play().catch(() => {});
    }

    btnMute.addEventListener("click", () => {
        isMuted = !isMuted;
        localStorage.setItem("pr3d_muted", isMuted ? "1" : "0");
        syncMuteUi();
    });

    // Intro Splash Logic
    let introDone = false;
    let assetsReady = false;
    let introStartedSpeech = false;
    let introTimer = null;

    function triggerIntroVoice() {
        if (introStartedSpeech || isMuted) return;
        introStartedSpeech = true;
        if (bridge && typeof bridge.playIntroVoice === "function") {
            try { bridge.playIntroVoice(); } catch (_) {}
        } else {
            try { introAudio.play().catch(() => {}); } catch (_) {}
        }
    }

    let introVoiceDoneFlag = false;
    function finishIntro() {
        if (introDone) return;
        introDone = true;
        if (introTimer) { clearTimeout(introTimer); introTimer = null; }
        try { introAudio.pause(); } catch (_) {}
        if (bridge && typeof bridge.stopIntroVoice === "function") {
            try { bridge.stopIntroVoice(); } catch (_) {}
        }
        introScreen.classList.add("hidden");
        startScreen.classList.remove("hidden");
        state = "menu";
        quoteIdx = (quoteIdx + 1) % CYRUS_QUOTES.length;
        updateQuotes();
        updateStartBanner();
    }

    window.onIntroVoiceComplete = () => {
        introVoiceDoneFlag = true;
        if (assetsReady && !introDone) {
            setTimeout(finishIntro, 250);
        }
    };

    introAudio.addEventListener("ended", () => {
        introVoiceDoneFlag = true;
        if (assetsReady && !introDone && (!bridge || typeof bridge.playIntroVoice !== "function")) {
            finishIntro();
        }
    });

    introScreen.addEventListener("click", () => {
        triggerIntroVoice();
    });

    btnSkipIntro.addEventListener("click", (e) => {
        e.stopPropagation();
        triggerIntroVoice();
        if (assetsReady) finishIntro();
    });

    // =========================================================================
    //  Game State
    // =========================================================================
    let state = "intro"; // "intro" | "menu" | "playing" | "paused" | "gameover"
    let currentQuality = loadQuality();
    let currentDiff = localStorage.getItem("pr3d_diff") || "hard";
    if (!DIFFICULTY_PRESETS[currentDiff]) currentDiff = "hard";
    let debugMode = 2;

    let bestScore = loadBestScore();
    let totalCoins = loadTotalCoins();
    let score = 0;
    let distance = 0;
    let runCoins = 0;
    let speed = DIFFICULTY_PRESETS[currentDiff].baseSpeed;
    let timeElapsed = 0;
    let frameCount = 0;
    let shakePower = 0;
    let slowMoTimer = 0;
    let crashTimer = 0;
    let stumbleActive = false;
    let comboCount = 0;
    let comboTimer = 0;

    // Power-up timers
    let magnetTimer = 0;
    let shieldTimer = 0;
    let doubleTimer = 0;

    // Player physics
    let targetLane = 1;
    let playerX = 0;
    let playerY = 0;
    let playerVelY = 0;
    let isJumping = false;
    let isSliding = false;
    let slideTimer = 0;
    let laneBank = 0;
    let squashY = 1;
    let cameraDip = 0;
    let footstepTimer = 0;

    // Spawning
    let spawnDistAccum = 0;
    let nextWaveSpacing = 28;

    // Active entities
    let activeObstacles = [];
    let activeTrains = [];
    let activeCoins = [];
    let activePowerups = [];
    let particleBursts = [];
    let dustParticles = [];
    let dustSpawnTimer = 0;
    let fireFlickerItems = [];
    let animatedFlags = [];
    let cloudMesh = null;

    // FPS tracking
    let fpsFrames = 0;
    let fpsAccum = 0;
    let fpsValue = 60;

    // =========================================================================
    //  Three.js Scene & Zero-Lag Lighting
    // =========================================================================
    const renderer = new THREE.WebGLRenderer({
        canvas,
        antialias: false,
        powerPreference: "high-performance",
        precision: "mediump",
        stencil: false,
        alpha: false
    });
    renderer.outputEncoding = THREE.sRGBEncoding;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.18;
    renderer.shadowMap.enabled = false; // Replaced with razor-sharp grounded contact shadows!

    const scene = new THREE.Scene();
    scene.background = new THREE.Color(0xC97C56);
    scene.fog = new THREE.Fog(0xDA9767, QUALITY_PRESETS[currentQuality].fogNear, QUALITY_PRESETS[currentQuality].fogFar);

    const camera = new THREE.PerspectiveCamera(63, window.innerWidth / window.innerHeight, 0.2, 290);
    camera.position.set(0, 4.9, 9.7);
    camera.lookAt(0, 2.0, -18);

    const hemiLight = new THREE.HemisphereLight(0xFFE7BC, 0x2F2744, 0.98);
    scene.add(hemiLight);

    const sunLight = new THREE.DirectionalLight(0xFFD596, 2.0);
    sunLight.position.set(18, 26, -20);
    sunLight.castShadow = false;
    sunLight.shadow.mapSize.width = QUALITY_PRESETS[currentQuality].shadowSize;
    sunLight.shadow.mapSize.height = QUALITY_PRESETS[currentQuality].shadowSize;
    sunLight.shadow.camera.near = 4;
    sunLight.shadow.camera.far = 52;
    sunLight.shadow.camera.left = -9;
    sunLight.shadow.camera.right = 9;
    sunLight.shadow.camera.top = 16;
    sunLight.shadow.camera.bottom = -6;
    sunLight.shadow.bias = -0.0004;
    sunLight.shadow.normalBias = 0.025;
    scene.add(sunLight);

    const rimLight = new THREE.DirectionalLight(0xFFB55A, 1.0);
    rimLight.position.set(-10, 12, -24);
    scene.add(rimLight);

    // Zero dynamic PointLights: massive forward-rendering FPS boost on mobile WebView!
    // ZERO PMREM / scene.environment lookups — replaced by blazing-fast 256x256 baked MatCap shaders!
    // =========================================================================
    //  Load High-Resolution 2K PBR Textures
    // =========================================================================
    const loadingManager = new THREE.LoadingManager();
    const texLoader = new THREE.TextureLoader(loadingManager);
    const maxAniso = Math.min(4, renderer.capabilities.getMaxAnisotropy() || 1);

    function loadTex(url, rx = 1, ry = 1, isColor = true) {
        const t = texLoader.load(url);
        t.wrapS = THREE.RepeatWrapping;
        t.wrapT = THREE.RepeatWrapping;
        t.repeat.set(rx, ry);
        t.anisotropy = maxAniso;
        t.generateMipmaps = true;
        t.minFilter = THREE.LinearMipmapLinearFilter;
        t.magFilter = THREE.LinearFilter;
        if (isColor) t.encoding = THREE.sRGBEncoding;
        return t;
    }

    function makeGlowTex(inner, mid, outer) {
        const c = document.createElement("canvas");
        c.width = 128; c.height = 128;
        const ctx = c.getContext("2d");
        const g = ctx.createRadialGradient(64, 64, 3, 64, 64, 62);
        g.addColorStop(0, inner); g.addColorStop(0.35, mid); g.addColorStop(1, outer);
        ctx.fillStyle = g; ctx.fillRect(0, 0, 128, 128);
        return new THREE.CanvasTexture(c);
    }

    // Baked 256x256 Sunset Gold / Bronze / Iron MatCap Generator (~1/5th GPU cost of PBR!)
    function makeMatcapTex(hiCol, midCol, coreCol, rimCol, darkCol) {
        const c = document.createElement("canvas");
        c.width = 256; c.height = 256;
        const ctx = c.getContext("2d");
        ctx.fillStyle = darkCol;
        ctx.fillRect(0, 0, 256, 256);
        // Base metallic sphere gradient
        const base = ctx.createRadialGradient(112, 92, 16, 128, 128, 128);
        base.addColorStop(0.0, hiCol);
        base.addColorStop(0.28, midCol);
        base.addColorStop(0.68, coreCol);
        base.addColorStop(1.0, darkCol);
        ctx.fillStyle = base;
        ctx.fillRect(0, 0, 256, 256);
        // Warm sunset specular hotspot
        const spec = ctx.createRadialGradient(168, 86, 4, 168, 86, 72);
        spec.addColorStop(0.0, "rgba(255,252,224,0.95)");
        spec.addColorStop(0.35, "rgba(255,210,115,0.55)");
        spec.addColorStop(1.0, "rgba(255,160,60,0)");
        ctx.fillStyle = spec;
        ctx.fillRect(0, 0, 256, 256);
        // Turquoise sky rim reflection along lower-left edge
        const rim = ctx.createRadialGradient(54, 186, 10, 54, 186, 98);
        rim.addColorStop(0.0, rimCol);
        rim.addColorStop(1.0, "rgba(46,139,139,0)");
        ctx.fillStyle = rim;
        ctx.fillRect(0, 0, 256, 256);
        const tex = new THREE.CanvasTexture(c);
        tex.encoding = THREE.sRGBEncoding;
        return tex;
    }

    function makeContactShadowTex() {
        const c = document.createElement("canvas");
        c.width = 64; c.height = 64;
        const ctx = c.getContext("2d");
        const g = ctx.createRadialGradient(32, 32, 2, 32, 32, 30);
        g.addColorStop(0.0, "rgba(18,10,8,0.62)");
        g.addColorStop(0.55, "rgba(18,10,8,0.30)");
        g.addColorStop(1.0, "rgba(18,10,8,0)");
        ctx.fillStyle = g;
        ctx.fillRect(0, 0, 64, 64);
        return new THREE.CanvasTexture(c);
    }

    function makeFlameTex() {
        const c = document.createElement("canvas");
        c.width = 128; c.height = 128;
        const ctx = c.getContext("2d");
        const g = ctx.createRadialGradient(64, 86, 5, 64, 68, 56);
        g.addColorStop(0, "rgba(255,255,220,1)");
        g.addColorStop(0.32, "rgba(255,190,42,0.92)");
        g.addColorStop(0.66, "rgba(235,82,18,0.52)");
        g.addColorStop(1, "rgba(180,25,0,0)");
        ctx.fillStyle = g;
        ctx.beginPath();
        ctx.moveTo(64, 6);
        ctx.quadraticCurveTo(118, 68, 64, 122);
        ctx.quadraticCurveTo(10, 68, 64, 6);
        ctx.fill();
        return new THREE.CanvasTexture(c);
    }

    const TEX = {
        roadAlbedo:    loadTex("textures/road_albedo.jpg", 1, 2, true),
        roadNormal:    loadTex("textures/road_normal.jpg", 1, 2, false),
        roadRough:     loadTex("textures/road_roughness.jpg", 1, 2, false),

        carpetAlbedo:  loadTex("textures/carpet_albedo.jpg", 1, 2, true),
        carpetNormal:  loadTex("textures/carpet_normal.jpg", 1, 2, false),

        colAlbedo:     loadTex("textures/column_albedo.jpg", 1, 1, true),
        colNormal:     loadTex("textures/column_normal.jpg", 1, 1, false),
        colRough:      loadTex("textures/column_roughness.jpg", 1, 1, false),

        glazedAlbedo:  loadTex("textures/glazed_tile_albedo.jpg", 2, 1, true),
        glazedNormal:  loadTex("textures/glazed_tile_normal.jpg", 2, 1, false),
        glazedRough:   loadTex("textures/glazed_tile_roughness.jpg", 2, 1, false),

        wallAlbedo:    loadTex("textures/wall_relief_albedo.jpg", 2, 1, true),
        wallNormal:    loadTex("textures/wall_relief_normal.jpg", 2, 1, false),
        wallRough:     loadTex("textures/wall_relief_roughness.jpg", 2, 1, false),

        goldAlbedo:    loadTex("textures/gold_albedo.jpg", 1, 1, true),
        goldNormal:    loadTex("textures/gold_normal.jpg", 1, 1, false),
        goldRough:     loadTex("textures/gold_roughness.jpg", 1, 1, false),

        bronzeAlbedo:  loadTex("textures/bronze_albedo.jpg", 1, 1, true),
        bronzeNormal:  loadTex("textures/bronze_normal.jpg", 1, 1, false),

        ironAlbedo:    loadTex("textures/sasanian_iron_albedo.jpg", 2, 1, true),
        ironNormal:    loadTex("textures/sasanian_iron_normal.jpg", 2, 1, false),
        ironRough:     loadTex("textures/sasanian_iron_roughness.jpg", 2, 1, false),

        coinAlbedo:    loadTex("textures/coin_albedo.png", 1, 1, true),
        coinNormal:    loadTex("textures/coin_normal.png", 1, 1, false),

        bannerAlbedo:  loadTex("textures/banner_albedo.png", 1, 1, true),
        iranFlag:      loadTex("textures/iran_flag_albedo.png", 1, 1, true),
        cloudLayer:    loadTex("textures/sky_cloud_layer.png", 2, 1, true),
        faravahar:     loadTex("textures/faravahar_emblem.png", 1, 1, true),

        sandAlbedo:    loadTex("textures/sand_albedo.jpg", 14, 14, true),
        sandNormal:    loadTex("textures/sand_normal.jpg", 14, 14, false),

        coinGlow:      makeGlowTex("rgba(255,248,190,0.95)", "rgba(212,175,55,0.42)", "rgba(212,175,55,0)"),
        sunGlow:       makeGlowTex("rgba(255,252,216,1)", "rgba(255,185,95,0.48)", "rgba(255,130,50,0)"),
        headlightGlow: makeGlowTex("rgba(255,236,160,1)", "rgba(255,155,35,0.55)", "rgba(255,80,0,0)"),
        flame:         makeFlameTex(),
        goldMatcap:    makeMatcapTex("#FFF7C2", "#F7C948", "#B87E14", "rgba(79,209,197,0.42)", "#3A2204"),
        bronzeMatcap:  makeMatcapTex("#FFE2A8", "#C9853B", "#7D481A", "rgba(79,209,197,0.30)", "#2B1608"),
        ironMatcap:    makeMatcapTex("#FFD99A", "#7A8999", "#3B4652", "rgba(79,209,197,0.45)", "#141A22"),
        contactShadow: makeContactShadowTex()
    };

    // v9.0 Mobile WebView Ultra-Fast Shaders: Baked MatCap Metals + Crisp Phong Glaze + Lambert Stone/Cloth
    const matRoad = new THREE.MeshPhongMaterial({ map: TEX.roadAlbedo, specular: 0x6B4E32, shininess: 18 });
    const matCarpet = new THREE.MeshLambertMaterial({ map: TEX.carpetAlbedo });
    const matColumn = new THREE.MeshLambertMaterial({ map: TEX.colAlbedo });
    const matGlazed = new THREE.MeshPhongMaterial({ map: TEX.glazedAlbedo, specular: 0x7FFFE8, shininess: 56, emissive: 0x0A2424, emissiveIntensity: 0.22 });
    const matWall = new THREE.MeshLambertMaterial({ map: TEX.wallAlbedo });
    const matGold = new THREE.MeshMatcapMaterial({ matcap: TEX.goldMatcap, map: TEX.goldAlbedo, color: 0xFFE58F });
    const matBronze = new THREE.MeshMatcapMaterial({ matcap: TEX.bronzeMatcap, map: TEX.bronzeAlbedo, color: 0xE6B07A });
    const matIron = new THREE.MeshMatcapMaterial({ matcap: TEX.ironMatcap, map: TEX.ironAlbedo, color: 0xC9D6E3 });
    const matCoinFace = new THREE.MeshMatcapMaterial({ matcap: TEX.goldMatcap, map: TEX.coinAlbedo, color: 0xFFF0A6 });
    const matBanner = new THREE.MeshLambertMaterial({ map: TEX.bannerAlbedo, side: THREE.DoubleSide });
    const matIranFlag = new THREE.MeshLambertMaterial({ map: TEX.iranFlag, side: THREE.DoubleSide });
    const matSand = new THREE.MeshLambertMaterial({ map: TEX.sandAlbedo });
    const matLimestone = new THREE.MeshLambertMaterial({ color: 0xF2DFBC });
    const matLapis = new THREE.MeshPhongMaterial({ color: 0x1F4885, specular: 0x6BA4FF, shininess: 48, emissive: 0x07132B, emissiveIntensity: 0.25 });
    const matTurquoise = new THREE.MeshPhongMaterial({ color: 0x2FA3A3, specular: 0x9EFFF5, shininess: 60, emissive: 0x082A2A, emissiveIntensity: 0.26 });
    const matCream = new THREE.MeshLambertMaterial({ color: 0xF7EAD0 });
    const matCrimson = new THREE.MeshLambertMaterial({ color: 0xA82428 });

    loadingManager.onProgress = (url, loaded, total) => {
        const pct = Math.min(100, Math.round((loaded / Math.max(1, total)) * 100));
        loadingBar.style.width = `${pct}%`;
        loadingPct.textContent = `${toFa(pct)}٪`;
    };

    loadingManager.onLoad = () => {
        assetsReady = true;
        loadingBar.style.width = "100%";
        loadingPct.textContent = "۱۰۰٪";
        try { renderer.compile(scene, camera); } catch (_) {}
        if (bridge && typeof bridge.isIntroVoiceFinished === "function" && bridge.isIntroVoiceFinished()) {
            introVoiceDoneFlag = true;
        }
        if (!introVoiceDoneFlag) {
            triggerIntroVoice();
            introTimer = setTimeout(finishIntro, 2850);
        } else {
            introTimer = setTimeout(finishIntro, 600);
        }
    };

    setTimeout(() => {
        if (!assetsReady) {
            assetsReady = true;
            try { renderer.compile(scene, camera); } catch (_) {}
            introTimer = setTimeout(finishIntro, 2200);
        }
    }, 5500);

    // =========================================================================
    //  Environment: Sunset Sky, Clouds, Faravahar, Turquoise Domes & Zagros
    // =========================================================================
    function buildEnvironment() {
        const skyCanvas = document.createElement("canvas");
        skyCanvas.width = 32; skyCanvas.height = 512;
        const ctx = skyCanvas.getContext("2d");
        const grad = ctx.createLinearGradient(0, 0, 0, 512);
        grad.addColorStop(0.0, "#0B1B36");
        grad.addColorStop(0.24, "#1B3A6B");
        grad.addColorStop(0.48, "#9E5650");
        grad.addColorStop(0.68, "#E08E52");
        grad.addColorStop(0.84, "#F8C87A");
        grad.addColorStop(1.0, "#DA9767");
        ctx.fillStyle = grad; ctx.fillRect(0, 0, 32, 512);
        const skyTex = new THREE.CanvasTexture(skyCanvas);
        skyTex.encoding = THREE.sRGBEncoding;

        scene.add(new THREE.Mesh(
            new THREE.SphereGeometry(245, 22, 22),
            new THREE.MeshBasicMaterial({ map: skyTex, side: THREE.BackSide, fog: false })
        ));

        cloudMesh = new THREE.Mesh(
            new THREE.SphereGeometry(225, 20, 14, 0, Math.PI * 2, 0, Math.PI * 0.52),
            new THREE.MeshBasicMaterial({ map: TEX.cloudLayer, transparent: true, opacity: 0.55, side: THREE.BackSide, depthWrite: false, fog: false })
        );
        scene.add(cloudMesh);

        const sunSprite = new THREE.Sprite(new THREE.SpriteMaterial({
            map: TEX.sunGlow, transparent: true, fog: false, depthWrite: false, blending: THREE.AdditiveBlending
        }));
        sunSprite.scale.set(88, 88, 1);
        sunSprite.position.set(18, 25, -185);
        scene.add(sunSprite);

        // Dramatic golden sunset god-ray shafts (zero light cost!)
        const rayMat = new THREE.MeshBasicMaterial({
            color: 0xFFE29A, transparent: true, opacity: 0.085,
            blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide, fog: false
        });
        for (let r = 0; r < 3; r++) {
            const ray = new THREE.Mesh(new THREE.PlaneGeometry(16, 130), rayMat);
            ray.position.set(-10 + r * 18, 34, -158);
            ray.rotation.z = -0.3 + r * 0.1;
            scene.add(ray);
        }

        const fara = new THREE.Sprite(new THREE.SpriteMaterial({
            map: TEX.faravahar, transparent: true, fog: false, depthWrite: false, opacity: 0.85
        }));
        fara.scale.set(110, 55, 1);
        fara.position.set(0, 38, -172);
        scene.add(fara);

        // Distant Zagros mountains + turquoise Persian domes
        const mMat = new THREE.MeshBasicMaterial({ color: 0x5B3D42, transparent: true, opacity: 0.72 });
        for (let i = -6; i <= 6; i++) {
            const h = 22 + ((Math.abs(i) * 17 + 7) % 28);
            const cone = new THREE.Mesh(new THREE.ConeGeometry(28, h, 5), mMat);
            cone.position.set(i * 26, h * 0.5 - 3, -176 - (Math.abs(i) % 3) * 8);
            scene.add(cone);
        }

        // Distant turquoise palace domes flanking the horizon
        [-38, 38].forEach((dx) => {
            const dome = new THREE.Mesh(
                new THREE.SphereGeometry(8.5, 16, 12, 0, Math.PI * 2, 0, Math.PI * 0.6),
                new THREE.MeshBasicMaterial({ color: 0x2E8B8B, transparent: true, opacity: 0.65 })
            );
            dome.position.set(dx, 9, -150);
            scene.add(dome);
            const spire = new THREE.Mesh(new THREE.ConeGeometry(1.0, 5, 8), new THREE.MeshBasicMaterial({ color: 0xD4AF37 }));
            spire.position.set(dx, 19.5, -150);
            scene.add(spire);
        });

        const desert = new THREE.Mesh(new THREE.PlaneGeometry(420, 360), matSand);
        desert.rotation.x = -Math.PI / 2;
        desert.position.set(0, -1.65, -110);
        scene.add(desert);
    }
    buildEnvironment();

    // =========================================================================
    //  Modular Persepolis Track Segments with Persian Carpets, Flags & Lanterns
    // =========================================================================
    const trackSegments = [];

    function createSculptedColumn() {
        const g = new THREE.Group();
        const plinth = new THREE.Mesh(new THREE.BoxGeometry(1.68, 0.55, 1.68), matLimestone);
        plinth.position.y = 0.275; g.add(plinth);

        const bell = new THREE.Mesh(new THREE.CylinderGeometry(0.62, 0.82, 0.48, 16), matGlazed);
        bell.position.y = 0.78; g.add(bell);

        const torus = new THREE.Mesh(new THREE.TorusGeometry(0.58, 0.09, 8, 16), matGold);
        torus.rotation.x = Math.PI / 2; torus.position.y = 1.04; g.add(torus);

        const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.46, 0.54, 8.2, 16), matColumn);
        shaft.position.y = 5.15; g.add(shaft);

        const collar = new THREE.Mesh(new THREE.CylinderGeometry(0.6, 0.48, 0.55, 12), matGlazed);
        collar.position.y = 9.48; g.add(collar);

        const cap = new THREE.Mesh(new THREE.BoxGeometry(1.65, 0.72, 0.96), matLimestone);
        cap.position.y = 10.06; g.add(cap);

        const bullGeo = new THREE.CylinderGeometry(0.26, 0.22, 0.92, 8);
        const bL = new THREE.Mesh(bullGeo, matGold);
        bL.rotation.z = Math.PI / 2; bL.position.set(-0.92, 10.12, 0); g.add(bL);
        const bR = bL.clone(); bR.position.x = 0.92; g.add(bR);

        return g;
    }

    function createFlagMesh(useIranFlag) {
        const geo = new THREE.PlaneGeometry(1.4, 3.2, 5, 8);
        const mesh = new THREE.Mesh(geo, useIranFlag ? matIranFlag : matBanner);
        animatedFlags.push({ mesh, basePos: new Float32Array(geo.attributes.position.array), phase: Math.random() * Math.PI * 2 });
        return mesh;
    }

    function createLantern() {
        const g = new THREE.Group();
        const body = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.16, 0.52, 8), matGold);
        g.add(body);
        const glow = new THREE.Sprite(new THREE.SpriteMaterial({
            map: TEX.headlightGlow, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending
        }));
        glow.scale.set(1.6, 1.6, 1);
        g.add(glow);
        return g;
    }

    function createGateOfAllNations() {
        const g = new THREE.Group();
        const pGeo = new THREE.BoxGeometry(2.3, 12.2, 2.6);
        const pL = new THREE.Mesh(pGeo, matWall); pL.position.set(-TRACK_WIDTH / 2 - 1.65, 6.1, 0); g.add(pL);
        const pR = pL.clone(); pR.position.x = TRACK_WIDTH / 2 + 1.65; g.add(pR);

        const lintel = new THREE.Mesh(new THREE.BoxGeometry(TRACK_WIDTH + 6.4, 2.5, 2.9), matGlazed);
        lintel.position.set(0, 12.1, 0); g.add(lintel);

        const cornice = new THREE.Mesh(new THREE.BoxGeometry(TRACK_WIDTH + 7.2, 0.45, 3.25), matGold);
        cornice.position.set(0, 13.5, 0); g.add(cornice);

        for (let x = -7; x <= 7; x += 2) {
            const m = new THREE.Mesh(new THREE.BoxGeometry(1.05, 0.85, 0.9), matLimestone);
            m.position.set(x, 14.1, 0); g.add(m);
        }

        // Flanking Iranian flags & Derafsh banners
        const fL = createFlagMesh(true); fL.position.set(-TRACK_WIDTH / 2 - 0.15, 8.6, 1.5); g.add(fL);
        const fR = createFlagMesh(false); fR.position.set(TRACK_WIDTH / 2 + 0.15, 8.6, 1.5); g.add(fR);

        // Hanging Persian brass lanterns under the arch
        [-2.8, 2.8].forEach((lx) => {
            const lan = createLantern(); lan.position.set(lx, 10.3, 0); g.add(lan);
        });

        return g;
    }

    function buildTrackSegment(zPos, withGate) {
        const seg = new THREE.Group();
        seg.position.z = zPos;

        // Main carved Persepolis sandstone road
        const road = new THREE.Mesh(new THREE.PlaneGeometry(TRACK_WIDTH, SEGMENT_LEN), matRoad);
        road.rotation.x = -Math.PI / 2;
        road.receiveShadow = false;
        seg.add(road);

        // Royal Persian medallion carpet runner down the center lane!
        const carpet = new THREE.Mesh(new THREE.PlaneGeometry(2.35, SEGMENT_LEN - 0.2), matCarpet);
        carpet.rotation.x = -Math.PI / 2;
        carpet.position.y = 0.022;
        carpet.receiveShadow = false;
        seg.add(carpet);

        // Side relief walls & gold coping
        const wallGeo = new THREE.BoxGeometry(1.2, 1.65, SEGMENT_LEN);
        const wallL = new THREE.Mesh(wallGeo, matWall); wallL.position.set(-TRACK_WIDTH / 2 - 0.6, 0.82, 0); seg.add(wallL);
        const wallR = wallL.clone(); wallR.position.x = TRACK_WIDTH / 2 + 0.6; seg.add(wallR);

        const copeGeo = new THREE.BoxGeometry(1.36, 0.18, SEGMENT_LEN);
        const cL = new THREE.Mesh(copeGeo, matGold); cL.position.set(-TRACK_WIDTH / 2 - 0.6, 1.72, 0); seg.add(cL);
        const cR = cL.clone(); cR.position.x = TRACK_WIDTH / 2 + 0.6; seg.add(cR);

        // Stepped Achaemenid battlements batched via InstancedMesh (10 draw calls -> 1!)
        const merlonGeo = new THREE.BoxGeometry(0.56, 0.56, 0.92);
        const merlonInst = new THREE.InstancedMesh(merlonGeo, matLimestone, 10);
        const mDummy = new THREE.Object3D();
        let mIdx = 0;
        for (let mz = -9; mz <= 9; mz += 4.5) {
            mDummy.position.set(-TRACK_WIDTH / 2 - 0.6, 2.08, mz);
            mDummy.updateMatrix();
            merlonInst.setMatrixAt(mIdx++, mDummy.matrix);
            mDummy.position.set(TRACK_WIDTH / 2 + 0.6, 2.08, mz);
            mDummy.updateMatrix();
            merlonInst.setMatrixAt(mIdx++, mDummy.matrix);
        }
        merlonInst.instanceMatrix.needsUpdate = true;
        seg.add(merlonInst);

        // Gilded bronze curb trim strips catching sunset light
        const curbGeo = new THREE.BoxGeometry(0.16, 0.08, SEGMENT_LEN);
        const cbL = new THREE.Mesh(curbGeo, matGold); cbL.position.set(-TRACK_WIDTH / 2 + 0.08, 0.04, 0); seg.add(cbL);
        const cbR = cbL.clone(); cbR.position.x = TRACK_WIDTH / 2 - 0.08; seg.add(cbR);

        // Apadana colonnades + fluttering Iranian banners
        [-6.5, 6.5].forEach((cz) => {
            const colL = createSculptedColumn(); colL.position.set(-7.1, 0, cz); seg.add(colL);
            const colR = createSculptedColumn(); colR.position.set(7.1, 0, cz); seg.add(colR);
        });

        const flagL = createFlagMesh(true); flagL.position.set(-6.0, 5.2, 0); seg.add(flagL);
        const flagR = createFlagMesh(true); flagR.position.set(6.0, 5.2, 0); seg.add(flagR);

        // Wall lanterns
        const lL = createLantern(); lL.position.set(-TRACK_WIDTH / 2 - 0.6, 2.3, 0); seg.add(lL);
        const lR = createLantern(); lR.position.set(TRACK_WIDTH / 2 + 0.6, 2.3, 0); seg.add(lR);

        if (withGate) seg.add(createGateOfAllNations());
        scene.add(seg);
        return seg;
    }

    for (let i = 0; i < SEGMENT_COUNT; i++) {
        trackSegments.push(buildTrackSegment(14 - i * SEGMENT_LEN, i % 3 === 1));
    }

    // =========================================================================
    //  v10.0 Realistic Anatomical 3D Human Immortal Guard (~1:7 ratio, 2-segment limbs)
    // =========================================================================
    function buildImmortalGuard() {
        const root = new THREE.Group();
        const bodyPivot = new THREE.Group();
        root.add(bodyPivot);

        const matSkin = new THREE.MeshLambertMaterial({ color: 0xD69C72, emissive: 0x26140A, emissiveIntensity: 0.25 });
        const matHair = new THREE.MeshLambertMaterial({ color: 0x1A130F });
        const matEye = new THREE.MeshBasicMaterial({ color: 0x15100C });
        const matTrouser = new THREE.MeshLambertMaterial({ color: 0x252A36 });
        const matLeather = new THREE.MeshLambertMaterial({ color: 0x5B3A23 });
        const matCape = new THREE.MeshLambertMaterial({ color: 0x1B3E78, side: THREE.DoubleSide });

        // --- Pelvis / Hips & Layered Royal Pleated Skirt ---
        const pelvis = new THREE.Mesh(new THREE.CylinderGeometry(0.18, 0.21, 0.22, 12), matTrouser);
        pelvis.position.y = 0.94;
        bodyPivot.add(pelvis);

        const skirtOuter = new THREE.Mesh(new THREE.CylinderGeometry(0.22, 0.37, 0.56, 14, 1, true), matLapis);
        skirtOuter.position.y = 0.72;
        bodyPivot.add(skirtOuter);

        const skirtFront = new THREE.Mesh(new THREE.CylinderGeometry(0.18, 0.29, 0.48, 10, 1, true, -0.7, 1.4), matCream);
        skirtFront.position.set(0, 0.74, -0.02);
        bodyPivot.add(skirtFront);

        // Royal leather/gold belt & buckle
        const belt = new THREE.Mesh(new THREE.CylinderGeometry(0.215, 0.215, 0.11, 14), matLeather);
        belt.position.y = 0.99;
        bodyPivot.add(belt);
        const beltTrim = new THREE.Mesh(new THREE.TorusGeometry(0.218, 0.018, 6, 14), matGold);
        beltTrim.rotation.x = Math.PI / 2;
        beltTrim.position.y = 0.99;
        bodyPivot.add(beltTrim);
        const beltBuckle = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.055, 0.035, 10), matGold);
        beltBuckle.rotation.x = Math.PI / 2;
        beltBuckle.position.set(0, 0.99, -0.215);
        bodyPivot.add(beltBuckle);

        // --- Articulated Upper Torso Group (rotates/twists naturally at waist) ---
        const torsoGroup = new THREE.Group();
        torsoGroup.position.set(0, 1.0, 0);
        bodyPivot.add(torsoGroup);

        // Smooth anatomical LatheGeometry cuirass profile (athletic V-taper!)
        const torsoPts = [
            new THREE.Vector2(0.0, 0.0),
            new THREE.Vector2(0.19, 0.02),
            new THREE.Vector2(0.20, 0.16),
            new THREE.Vector2(0.26, 0.36),
            new THREE.Vector2(0.275, 0.48),
            new THREE.Vector2(0.21, 0.56),
            new THREE.Vector2(0.085, 0.60),
            new THREE.Vector2(0.0, 0.61)
        ];
        const torsoMesh = new THREE.Mesh(new THREE.LatheGeometry(torsoPts, 14), matTurquoise);
        torsoMesh.scale.set(1.08, 1.0, 0.78);
        torsoGroup.add(torsoMesh);

        // Gold lamellar shoulder-to-chest straps
        [-0.12, 0.12].forEach((sx) => {
            const strap = new THREE.Mesh(new THREE.BoxGeometry(0.055, 0.48, 0.045), matGold);
            strap.position.set(sx, 0.32, -0.195);
            strap.rotation.z = sx * -0.5;
            torsoGroup.add(strap);
        });

        // Gleaming 12-petal chest medallion rosette (front facing -Z)
        const medallion = new THREE.Mesh(new THREE.CylinderGeometry(0.095, 0.105, 0.045, 12), matGold);
        medallion.rotation.x = Math.PI / 2;
        medallion.position.set(0, 0.36, -0.22);
        torsoGroup.add(medallion);
        const chestRing = new THREE.Mesh(new THREE.TorusGeometry(0.102, 0.015, 6, 12), matGold);
        chestRing.position.set(0, 0.36, -0.242);
        torsoGroup.add(chestRing);
        const chestGem = new THREE.Mesh(new THREE.OctahedronGeometry(0.038, 0), matTurquoise);
        chestGem.position.set(0, 0.36, -0.245);
        torsoGroup.add(chestGem);

        // Broad rounded shoulder pauldrons
        [-0.295, 0.295].forEach((px) => {
            const p = new THREE.Mesh(new THREE.SphereGeometry(0.135, 10, 10), matTurquoise);
            p.scale.set(1.1, 0.82, 1.0);
            p.position.set(px, 0.50, 0);
            torsoGroup.add(p);
            const pTrim = new THREE.Mesh(new THREE.TorusGeometry(0.128, 0.018, 6, 12), matGold);
            pTrim.rotation.y = Math.PI / 2;
            pTrim.position.set(px, 0.49, 0);
            torsoGroup.add(pTrim);
        });

        // Flowing Royal Cape anchored at shoulders
        const capeGeo = new THREE.PlaneGeometry(0.58, 1.12, 4, 6);
        const cape = new THREE.Mesh(capeGeo, matCape);
        cape.position.set(0, 0.04, 0.26);
        cape.rotation.x = 0.28;
        torsoGroup.add(cape);
        const capeClasp = new THREE.Mesh(new THREE.BoxGeometry(0.62, 0.06, 0.045), matGold);
        capeClasp.position.set(0, 0.53, 0.16);
        torsoGroup.add(capeClasp);

        // --- Sculpted Neck, Realistic Head, Hair, Beard & Fluted Golden Crown ---
        const neck = new THREE.Mesh(new THREE.CylinderGeometry(0.072, 0.088, 0.14, 10), matSkin);
        neck.position.set(0, 0.62, 0);
        torsoGroup.add(neck);

        const headGroup = new THREE.Group();
        headGroup.position.set(0, 0.80, -0.01);
        torsoGroup.add(headGroup);

        const skull = new THREE.Mesh(new THREE.SphereGeometry(0.155, 14, 12), matSkin);
        skull.scale.set(0.90, 1.08, 0.98);
        headGroup.add(skull);

        // Sculpted nose bridge & brow ridge
        const nose = new THREE.Mesh(new THREE.ConeGeometry(0.026, 0.072, 6), matSkin);
        nose.rotation.x = -Math.PI / 2.2;
        nose.position.set(0, -0.01, -0.155);
        headGroup.add(nose);

        const brow = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.022, 0.03), matHair);
        brow.position.set(0, 0.042, -0.132);
        headGroup.add(brow);

        // Expressive eyes
        [-0.048, 0.048].forEach((ex) => {
            const eye = new THREE.Mesh(new THREE.SphereGeometry(0.018, 6, 6), matEye);
            eye.position.set(ex, 0.015, -0.140);
            headGroup.add(eye);
        });

        // Thick curly dark Achaemenid hair at back & sides
        const hairBack = new THREE.Mesh(new THREE.SphereGeometry(0.162, 12, 10), matHair);
        hairBack.scale.set(0.96, 1.02, 0.92);
        hairBack.position.set(0, 0.01, 0.045);
        headGroup.add(hairBack);

        // Sculpted tapered braided beard (NOT a blocky cube!)
        const mustache = new THREE.Mesh(new THREE.CylinderGeometry(0.018, 0.018, 0.11, 8), matHair);
        mustache.rotation.z = Math.PI / 2;
        mustache.position.set(0, -0.06, -0.135);
        headGroup.add(mustache);

        const beardMain = new THREE.Mesh(new THREE.ConeGeometry(0.095, 0.22, 10), matHair);
        beardMain.rotation.x = Math.PI;
        beardMain.scale.set(1.05, 1.0, 0.65);
        beardMain.position.set(0, -0.14, -0.105);
        headGroup.add(beardMain);

        // Fluted Golden Tiara Crown with turquoise cabochon
        const crown = new THREE.Mesh(new THREE.CylinderGeometry(0.195, 0.162, 0.26, 16), matGold);
        crown.position.set(0, 0.20, 0);
        headGroup.add(crown);
        const gemBand = new THREE.Mesh(new THREE.CylinderGeometry(0.168, 0.166, 0.055, 16), matTurquoise);
        gemBand.position.set(0, 0.11, 0);
        headGroup.add(gemBand);
        const centerGem = new THREE.Mesh(new THREE.OctahedronGeometry(0.042, 0), matTurquoise);
        centerGem.position.set(0, 0.115, -0.168);
        headGroup.add(centerGem);

        // --- Articulated 2-Segment Left Arm (Shoulder -> Elbow -> Forearm -> Hand) ---
        const armL = new THREE.Group();
        armL.position.set(-0.33, 0.48, 0);
        torsoGroup.add(armL);
        const upperArmL = new THREE.Mesh(new THREE.CylinderGeometry(0.068, 0.056, 0.30, 8), matLapis);
        upperArmL.position.y = -0.15;
        armL.add(upperArmL);
        const elbowJointL = new THREE.Mesh(new THREE.SphereGeometry(0.056, 8, 8), matSkin);
        elbowJointL.position.y = -0.30;
        armL.add(elbowJointL);

        const elbowL = new THREE.Group();
        elbowL.position.set(0, -0.30, 0);
        armL.add(elbowL);
        const forearmL = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.046, 0.28, 8), matTurquoise);
        forearmL.position.y = -0.14;
        elbowL.add(forearmL);
        const bracerTrimL = new THREE.Mesh(new THREE.TorusGeometry(0.049, 0.011, 6, 10), matGold);
        bracerTrimL.rotation.x = Math.PI / 2;
        bracerTrimL.position.y = -0.24;
        elbowL.add(bracerTrimL);
        const handL = new THREE.Mesh(new THREE.SphereGeometry(0.048, 8, 8), matSkin);
        handL.position.y = -0.30;
        elbowL.add(handL);

        // --- Articulated 2-Segment Right Arm + Bronze-Gold Immortal Spear ---
        const armR = new THREE.Group();
        armR.position.set(0.33, 0.48, 0);
        torsoGroup.add(armR);
        const upperArmR = new THREE.Mesh(new THREE.CylinderGeometry(0.068, 0.056, 0.30, 8), matLapis);
        upperArmR.position.y = -0.15;
        armR.add(upperArmR);
        const elbowJointR = new THREE.Mesh(new THREE.SphereGeometry(0.056, 8, 8), matSkin);
        elbowJointR.position.y = -0.30;
        armR.add(elbowJointR);

        const elbowR = new THREE.Group();
        elbowR.position.set(0, -0.30, 0);
        armR.add(elbowR);
        const forearmR = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.046, 0.28, 8), matTurquoise);
        forearmR.position.y = -0.14;
        elbowR.add(forearmR);
        const bracerTrimR = new THREE.Mesh(new THREE.TorusGeometry(0.049, 0.011, 6, 10), matGold);
        bracerTrimR.rotation.x = Math.PI / 2;
        bracerTrimR.position.y = -0.24;
        elbowR.add(bracerTrimR);
        const handR = new THREE.Mesh(new THREE.SphereGeometry(0.048, 8, 8), matSkin);
        handR.position.y = -0.30;
        elbowR.add(handR);

        // Spear mounted cleanly to right hand
        const spearShaft = new THREE.Mesh(new THREE.CylinderGeometry(0.024, 0.024, 2.35, 8), matBronze);
        spearShaft.rotation.x = Math.PI / 2.25;
        spearShaft.position.set(0.04, -0.30, -0.18);
        elbowR.add(spearShaft);
        const spearTip = new THREE.Mesh(new THREE.ConeGeometry(0.072, 0.34, 6), matGold);
        spearTip.rotation.x = -Math.PI / 2.25;
        spearTip.position.set(0.04, -0.06, -1.32);
        elbowR.add(spearTip);
        const spearGlint = new THREE.Sprite(SHARED_MAT.coinGlow);
        spearGlint.scale.set(0.52, 0.52, 1);
        spearGlint.position.set(0.04, -0.02, -1.44);
        elbowR.add(spearGlint);
        const spearPom = new THREE.Mesh(new THREE.SphereGeometry(0.072, 8, 8), matGold);
        spearPom.position.set(0.04, -0.56, 0.96);
        elbowR.add(spearPom);

        // --- Articulated 2-Segment Legs (Hip -> Thigh -> Knee -> Calf Greave -> Boot) ---
        function makeLeg(sideX) {
            const hip = new THREE.Group();
            hip.position.set(sideX, 0.88, 0);
            bodyPivot.add(hip);

            const thigh = new THREE.Mesh(new THREE.CylinderGeometry(0.098, 0.078, 0.44, 10), matTrouser);
            thigh.position.y = -0.22;
            hip.add(thigh);

            const kneeCap = new THREE.Mesh(new THREE.SphereGeometry(0.078, 8, 8), matBronze);
            kneeCap.position.set(0, -0.44, -0.015);
            hip.add(kneeCap);

            const knee = new THREE.Group();
            knee.position.set(0, -0.44, 0);
            hip.add(knee);

            const calf = new THREE.Mesh(new THREE.CylinderGeometry(0.078, 0.056, 0.40, 10), matBronze);
            calf.position.y = -0.20;
            knee.add(calf);

            const bootBase = new THREE.Mesh(new THREE.BoxGeometry(0.115, 0.095, 0.24), matLeather);
            bootBase.position.set(0, -0.40, -0.055);
            knee.add(bootBase);
            const bootToe = new THREE.Mesh(new THREE.SphereGeometry(0.058, 8, 8), matLeather);
            bootToe.scale.set(1.0, 0.72, 1.15);
            bootToe.position.set(0, -0.405, -0.17);
            knee.add(bootToe);

            return { hip, knee };
        }
        const leftLeg = makeLeg(-0.135);
        const rightLeg = makeLeg(0.135);

        // Shield Aura Dome
        const shieldAura = new THREE.Mesh(
            new THREE.SphereGeometry(1.42, 16, 16),
            new THREE.MeshBasicMaterial({ color: 0x4FD1C5, transparent: true, opacity: 0.25, blending: THREE.AdditiveBlending, depthWrite: false })
        );
        shieldAura.position.y = 1.15;
        shieldAura.visible = false;
        root.add(shieldAura);

        // Crisp grounded contact shadow decal (zero shadowMap cost!)
        const shadowDisc = new THREE.Mesh(
            new THREE.PlaneGeometry(1.45, 1.45),
            SHARED_MAT.contactShadow
        );
        shadowDisc.rotation.x = -Math.PI / 2;
        shadowDisc.position.y = 0.042;
        scene.add(shadowDisc);

        scene.add(root);
        return {
            root,
            bodyPivot,
            torsoGroup,
            cape,
            capeBase: new Float32Array(capeGeo.attributes.position.array),
            armL, elbowL,
            armR, elbowR,
            legL: leftLeg.hip, kneeL: leftLeg.knee,
            legR: rightLeg.hip, kneeR: rightLeg.knee,
            shieldAura,
            shadowDisc
        };
    }

    const player = buildImmortalGuard();

    // =========================================================================
    //  3D Sasanian Royal Armored Train (قطار ساسانی)
    // =========================================================================
    function createSasanianTrain(laneIdx, numCars = 2) {
        const g = new THREE.Group();
        const carLen = 9.2;
        const gap = 0.7;
        const totalLen = numCars * carLen + (numCars - 1) * gap;
        g.position.set(LANES[laneIdx], 0, -185 - totalLen * 0.5);

        const wheels = [];
        for (let c = 0; c < numCars; c++) {
            const zOff = -c * (carLen + gap);
            const car = new THREE.Group();
            car.position.z = zOff;

            // Armored hull
            const hull = new THREE.Mesh(new THREE.BoxGeometry(2.15, 2.75, carLen), matIron);
            hull.position.y = 1.85; hull.castShadow = false; hull.receiveShadow = false;
            const csTr = new THREE.Mesh(new THREE.PlaneGeometry(2.9, carLen + 0.8), SHARED_MAT.contactShadow); csTr.rotation.x = -Math.PI / 2; csTr.position.y = 0.038; car.add(csTr);
            car.add(hull);

            // Arched crimson & gold roof
            const roof = new THREE.Mesh(new THREE.BoxGeometry(2.28, 0.34, carLen + 0.15), matCrimson);
            roof.position.y = 3.36; car.add(roof);

            // Glowing stained-amber arched side windows (zero PointLight cost!)
            const winMat = new THREE.MeshBasicMaterial({ color: 0xFFC25C });
            for (let wz = -carLen * 0.3; wz <= carLen * 0.31; wz += carLen * 0.3) {
                const wL = new THREE.Mesh(new THREE.BoxGeometry(0.06, 0.72, 0.92), winMat);
                wL.position.set(-1.1, 2.15, wz); car.add(wL);
                const wR = wL.clone(); wR.position.x = 1.1; car.add(wR);
            }

            const trim = new THREE.Mesh(new THREE.BoxGeometry(2.32, 0.14, carLen + 0.2), matGold);
            trim.position.y = 3.16; car.add(trim);

            // Vaulted brass roof ridge & exhaust chimney
            const ridge = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.24, carLen + 0.1, 8), matGold);
            ridge.rotation.x = Math.PI / 2; ridge.position.set(0, 3.55, 0); car.add(ridge);

            // Front locomotive ram prow, winged Sasanian crown crest & projected track reflection decal
            if (c === 0) {
                const prow = new THREE.Mesh(new THREE.ConeGeometry(1.38, 1.4, 4), matBronze);
                prow.rotation.x = Math.PI / 2; prow.rotation.y = Math.PI / 4;
                prow.position.set(0, 0.95, carLen * 0.5 + 0.52); car.add(prow);

                // Winged Sasanian royal crest above cab
                const crestRing = new THREE.Mesh(new THREE.TorusGeometry(0.38, 0.06, 6, 14), matGold);
                crestRing.position.set(0, 3.86, carLen * 0.42); car.add(crestRing);
                const wingL = new THREE.Mesh(new THREE.BoxGeometry(0.95, 0.18, 0.08), matGold);
                wingL.position.set(-0.78, 3.88, carLen * 0.42); wingL.rotation.z = 0.22; car.add(wingL);
                const wingR = wingL.clone(); wingR.position.x = 0.78; wingR.rotation.z = -0.22; car.add(wingR);

                const chimney = new THREE.Mesh(new THREE.CylinderGeometry(0.22, 0.28, 0.85, 8), matBronze);
                chimney.position.set(0, 3.85, carLen * 0.15); car.add(chimney);

                // Projected warm headlight reflection pool on the road ahead (zero PointLight cost!)
                const trackGlow = new THREE.Mesh(
                    new THREE.PlaneGeometry(2.6, 8.2),
                    new THREE.MeshBasicMaterial({ map: TEX.headlightGlow, transparent: true, opacity: 0.45, blending: THREE.AdditiveBlending, depthWrite: false })
                );
                trackGlow.rotation.x = -Math.PI / 2;
                trackGlow.position.set(0, 0.04, carLen * 0.5 + 4.3);
                car.add(trackGlow);

                [-0.62, 0.62].forEach((hx) => {
                    const lamp = new THREE.Sprite(new THREE.SpriteMaterial({
                        map: TEX.headlightGlow, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending
                    }));
                    lamp.scale.set(1.95, 1.95, 1);
                    lamp.position.set(hx, 2.05, carLen * 0.5 + 0.45);
                    car.add(lamp);

                    const cone = new THREE.Mesh(
                        new THREE.ConeGeometry(1.15, 7.5, 10, 1, true),
                        new THREE.MeshBasicMaterial({ color: 0xFFB84D, transparent: true, opacity: 0.14, blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide })
                    );
                    cone.rotation.x = -Math.PI / 2;
                    cone.position.set(hx, 1.55, carLen * 0.5 + 4.1);
                    car.add(cone);
                });
            }

            // Rolling bronze/iron wheels
            const wGeo = new THREE.CylinderGeometry(0.42, 0.42, 0.22, 12);
            [-carLen * 0.32, carLen * 0.32].forEach((wz) => {
                [-1.12, 1.12].forEach((wx) => {
                    const w = new THREE.Mesh(wGeo, matBronze);
                    w.rotation.z = Math.PI / 2;
                    w.position.set(wx, 0.44, wz);
                    car.add(w);
                    wheels.push(w);
                });
            });

            g.add(car);
        }

        scene.add(g);
        activeTrains.push({
            mesh: g,
            lane: laneIdx,
            wheels,
            frontZ: carLen * 0.5,
            backZ: -(totalLen - carLen * 0.5),
            extraSpeed: currentDiff === "hard" ? 26 : 16
        });
    }

    // =========================================================================
    //  Shared Reusable Geometries & Materials (Zero Leak, Locked 60 FPS Ultra)
    // =========================================================================
    const OBS_GEO = {
        colBase: new THREE.BoxGeometry(1.58, 0.48, 1.58),
        colBell: new THREE.CylinderGeometry(0.58, 0.74, 0.34, 14),
        colShaft: new THREE.CylinderGeometry(0.52, 0.6, 4.4, 16),
        colCap: new THREE.BoxGeometry(1.72, 0.58, 1.12),
        rubble: new THREE.DodecahedronGeometry(0.22, 0),
        fireT1: new THREE.BoxGeometry(1.28, 0.22, 1.28),
        fireT2: new THREE.CylinderGeometry(0.38, 0.54, 0.48, 12),
        fireBowl: new THREE.CylinderGeometry(0.78, 0.4, 0.36, 12),
        fireCoals: new THREE.CylinderGeometry(0.64, 0.58, 0.12, 10),
        firePool: new THREE.PlaneGeometry(3.1, 3.1),
        shieldStand: new THREE.BoxGeometry(1.6, 0.24, 0.56),
        shieldBoard: new THREE.BoxGeometry(1.56, 0.98, 0.24),
        shieldRim: new THREE.BoxGeometry(1.68, 0.14, 0.3),
        shieldBoss: new THREE.CylinderGeometry(0.26, 0.3, 0.14, 12),
        archPost: new THREE.BoxGeometry(0.36, 3.5, 0.62),
        archBeam: new THREE.BoxGeometry(2.48, 1.65, 0.76),
        archTrim: new THREE.BoxGeometry(2.56, 0.18, 0.84),
        archSafe: new THREE.PlaneGeometry(2.1, 1.2),
        coinDisc: new THREE.CylinderGeometry(0.4, 0.4, 0.1, 16),
        puCore: new THREE.OctahedronGeometry(0.46, 0),
        puRing: new THREE.TorusGeometry(0.62, 0.045, 8, 22),
        contactSq: new THREE.PlaneGeometry(2.1, 2.1),
        contactTrain: new THREE.PlaneGeometry(2.9, 10.6)
    };
    const SHARED_MAT = {
        coals: new THREE.MeshBasicMaterial({ color: 0xFF4500 }),
        flameSprite: new THREE.SpriteMaterial({ map: TEX.flame, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending }),
        firePool: new THREE.MeshBasicMaterial({ map: TEX.headlightGlow, transparent: true, opacity: 0.44, blending: THREE.AdditiveBlending, depthWrite: false }),
        archSafe: new THREE.MeshBasicMaterial({ color: 0x4FD1C5, transparent: true, opacity: 0.30, blending: THREE.AdditiveBlending, depthWrite: false }),
        archLantern: new THREE.SpriteMaterial({ map: TEX.headlightGlow, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending }),
        coinGlow: new THREE.SpriteMaterial({ map: TEX.coinGlow, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending }),
        puRing: new THREE.MeshBasicMaterial({ color: 0xFFF3C4, transparent: true, opacity: 0.92 }),
        puMagnet: new THREE.MeshMatcapMaterial({ matcap: TEX.goldMatcap, color: 0xFFE57F }),
        puShield: new THREE.MeshPhongMaterial({ color: 0x4FD1C5, specular: 0xFFFFFF, shininess: 80, emissive: 0x1E6B64, emissiveIntensity: 0.55 }),
        puDouble: new THREE.MeshPhongMaterial({ color: 0xFF9F43, specular: 0xFFF3C4, shininess: 80, emissive: 0x7A420E, emissiveIntensity: 0.55 }),
        contactShadow: new THREE.MeshBasicMaterial({ map: TEX.contactShadow, transparent: true, depthWrite: false })
    };

    function createObstacle(type, laneIdx) {
        const g = new THREE.Group();
        g.position.set(LANES[laneIdx], 0, -168);

        const data = { mesh: g, type, lane: laneIdx, hitHalfW: 0.72, hitMinY: 0, hitMaxY: 2.2, hitHalfZ: 0.55, isFire: false, flameSprite: null };

        if (type === "column") {
            const base = new THREE.Mesh(OBS_GEO.colBase, matLimestone); base.position.y = 0.24; g.add(base);
            const bell = new THREE.Mesh(OBS_GEO.colBell, matGlazed); bell.position.y = 0.64; g.add(bell);
            const shaft = new THREE.Mesh(OBS_GEO.colShaft, matColumn);
            shaft.position.y = 2.95; shaft.castShadow = false; g.add(shaft);
            const cap = new THREE.Mesh(OBS_GEO.colCap, matGold); cap.position.y = 5.35; g.add(cap);
            const rubble = new THREE.Mesh(OBS_GEO.rubble, matLimestone); rubble.position.set(0.68, 0.14, 0.62); g.add(rubble);
            const csCol = new THREE.Mesh(OBS_GEO.contactSq, SHARED_MAT.contactShadow); csCol.rotation.x = -Math.PI / 2; csCol.position.y = 0.036; g.add(csCol);
            data.hitHalfW = 0.74; data.hitMaxY = 5.4; data.hitHalfZ = 0.64;
        } else if (type === "firebowl") {
            const t1 = new THREE.Mesh(OBS_GEO.fireT1, matLimestone); t1.position.y = 0.11; g.add(t1);
            const t2 = new THREE.Mesh(OBS_GEO.fireT2, matBronze); t2.position.y = 0.46; t2.castShadow = false; g.add(t2);
            const bowl = new THREE.Mesh(OBS_GEO.fireBowl, matGold); bowl.position.y = 0.84; g.add(bowl);
            const coals = new THREE.Mesh(OBS_GEO.fireCoals, SHARED_MAT.coals);
            coals.position.y = 1.0; g.add(coals);
            const flame = new THREE.Sprite(SHARED_MAT.flameSprite);
            flame.scale.set(1.75, 2.0, 1); flame.position.y = 1.62; g.add(flame);
            const groundPool = new THREE.Mesh(OBS_GEO.firePool, SHARED_MAT.firePool);
            groundPool.rotation.x = -Math.PI / 2; groundPool.position.y = 0.056; g.add(groundPool);
            const csFb = new THREE.Mesh(OBS_GEO.contactSq, SHARED_MAT.contactShadow); csFb.rotation.x = -Math.PI / 2; csFb.scale.set(0.85, 0.85, 1); csFb.position.y = 0.036; g.add(csFb);
            data.hitHalfW = 0.68; data.hitMaxY = 1.04; data.hitHalfZ = 0.56;
            data.isFire = true; data.flameSprite = flame;
        } else if (type === "shield") {
            const stand = new THREE.Mesh(OBS_GEO.shieldStand, matBronze); stand.position.y = 0.12; g.add(stand);
            const board = new THREE.Mesh(OBS_GEO.shieldBoard, matGlazed); board.position.y = 0.64; board.castShadow = false; g.add(board);
            const rim = new THREE.Mesh(OBS_GEO.shieldRim, matGold); rim.position.y = 1.08; g.add(rim);
            const boss = new THREE.Mesh(OBS_GEO.shieldBoss, matGold);
            boss.rotation.x = Math.PI / 2; boss.position.set(0, 0.64, 0.14); g.add(boss);
            const csSh = new THREE.Mesh(OBS_GEO.contactSq, SHARED_MAT.contactShadow); csSh.rotation.x = -Math.PI / 2; csSh.scale.set(1.0, 0.55, 1); csSh.position.y = 0.036; g.add(csSh);
            data.hitHalfW = 0.74; data.hitMaxY = 1.06; data.hitHalfZ = 0.34;
        } else if (type === "arch") {
            const pL = new THREE.Mesh(OBS_GEO.archPost, matWall); pL.position.set(-1.05, 1.75, 0); g.add(pL);
            const pR = new THREE.Mesh(OBS_GEO.archPost, matWall); pR.position.set(1.05, 1.75, 0); g.add(pR);
            const beam = new THREE.Mesh(OBS_GEO.archBeam, matGlazed);
            beam.position.set(0, 2.32, 0); beam.castShadow = false; g.add(beam);
            const trim = new THREE.Mesh(OBS_GEO.archTrim, matGold); trim.position.set(0, 1.48, 0); g.add(trim);
            const safeStrip = new THREE.Mesh(OBS_GEO.archSafe, SHARED_MAT.archSafe);
            safeStrip.rotation.x = -Math.PI / 2; safeStrip.position.y = 0.056; g.add(safeStrip);
            const archLantern = new THREE.Sprite(SHARED_MAT.archLantern);
            archLantern.scale.set(1.1, 1.1, 1); archLantern.position.set(0, 1.22, 0.42); g.add(archLantern);
            const csAr = new THREE.Mesh(OBS_GEO.contactSq, SHARED_MAT.contactShadow); csAr.rotation.x = -Math.PI / 2; csAr.scale.set(1.3, 0.65, 1); csAr.position.y = 0.036; g.add(csAr);
            data.hitHalfW = 0.88; data.hitMinY = 1.28; data.hitMaxY = 3.35; data.hitHalfZ = 0.44;
        }

        scene.add(g);
        activeObstacles.push(data);
    }

    function createCoin(laneIdx, zPos, yPos) {
        const g = new THREE.Group();
        g.position.set(LANES[laneIdx], yPos, zPos);
        const disc = new THREE.Mesh(OBS_GEO.coinDisc, [matGold, matCoinFace, matCoinFace]);
        disc.rotation.x = Math.PI / 2; g.add(disc);
        const glow = new THREE.Sprite(SHARED_MAT.coinGlow);
        glow.scale.set(1.4, 1.4, 1); g.add(glow);
        scene.add(g);
        activeCoins.push({ mesh: g, lane: laneIdx, collected: false });
    }

    function createPowerup(type, laneIdx, zPos) {
        const g = new THREE.Group();
        g.position.set(LANES[laneIdx], 1.35, zPos);
        const mat = type === "magnet" ? SHARED_MAT.puMagnet : type === "shield" ? SHARED_MAT.puShield : SHARED_MAT.puDouble;
        const core = new THREE.Mesh(OBS_GEO.puCore, mat);
        g.add(core);
        const ring = new THREE.Mesh(OBS_GEO.puRing, SHARED_MAT.puRing);
        g.add(ring);
        scene.add(g);
        activePowerups.push({ mesh: g, core, ring, type, phase: Math.random() * Math.PI * 2 });
    }

    // Astra 3D Studio Zero-Allocation Object Pools (no runtime GC or shader recompiles!)
    const shockRings = [];
    const ringGeo = new THREE.TorusGeometry(0.35, 0.055, 6, 20);
    const RING_POOL_SIZE = 10;
    for (let i = 0; i < RING_POOL_SIZE; i++) {
        const m = new THREE.Mesh(ringGeo, new THREE.MeshBasicMaterial({ color: 0xFFE57F, transparent: true, opacity: 0.0, blending: THREE.AdditiveBlending, depthWrite: false }));
        m.rotation.x = Math.PI / 2;
        m.visible = false;
        scene.add(m);
        shockRings.push({ mesh: m, life: 0, maxLife: 0.36, active: false });
    }
    let ringCursor = 0;
    function spawnShockRing(pos, colorHex = 0xFFE57F) {
        const slot = shockRings[ringCursor];
        ringCursor = (ringCursor + 1) % RING_POOL_SIZE;
        slot.mesh.position.copy(pos);
        slot.mesh.scale.setScalar(1.0);
        slot.mesh.material.color.setHex(colorHex);
        slot.mesh.material.opacity = 0.95;
        slot.mesh.visible = true;
        slot.life = 0.36;
        slot.maxLife = 0.36;
        slot.active = true;
    }

    const dustGeo = new THREE.SphereGeometry(0.14, 6, 6);
    const DUST_POOL_SIZE = 24;
    for (let i = 0; i < DUST_POOL_SIZE; i++) {
        const m = new THREE.Mesh(dustGeo, new THREE.MeshBasicMaterial({ color: 0xE6C89A, transparent: true, opacity: 0.0 }));
        m.visible = false;
        scene.add(m);
        dustParticles.push({ mesh: m, life: 0, maxLife: 0.38, vy: 0.7, vx: 0, active: false });
    }
    let dustCursor = 0;
    function spawnDust(count = 1) {
        for (let i = 0; i < count; i++) {
            const slot = dustParticles[dustCursor];
            dustCursor = (dustCursor + 1) % DUST_POOL_SIZE;
            slot.mesh.position.set(playerX + (Math.random() - 0.5) * 0.55, 0.14, 0.3);
            slot.mesh.scale.setScalar(1.0);
            slot.mesh.material.opacity = 0.58;
            slot.mesh.visible = true;
            slot.life = 0.38;
            slot.maxLife = 0.38;
            slot.vy = 0.7;
            slot.vx = (Math.random() - 0.5) * 0.8;
            slot.active = true;
        }
    }

    const burstGeo = new THREE.OctahedronGeometry(0.11, 0);
    const BURST_POOL_SIZE = 48;
    for (let i = 0; i < BURST_POOL_SIZE; i++) {
        const m = new THREE.Mesh(burstGeo, new THREE.MeshBasicMaterial({ color: 0xFFE57F, transparent: true, opacity: 0.0 }));
        m.visible = false;
        scene.add(m);
        particleBursts.push({ mesh: m, vx: 0, vy: 0, vz: 0, life: 0, maxLife: 0.42, active: false });
    }
    let burstCursor = 0;
    function spawnBurst(pos, colorHex = 0xFFE57F, count = 10) {
        for (let i = 0; i < count; i++) {
            const slot = particleBursts[burstCursor];
            burstCursor = (burstCursor + 1) % BURST_POOL_SIZE;
            slot.mesh.position.copy(pos);
            slot.mesh.material.color.setHex(colorHex);
            slot.mesh.material.opacity = 1.0;
            slot.mesh.visible = true;
            const ang = (i / count) * Math.PI * 2;
            const spd = 3.0 + Math.random() * 2.5;
            slot.vx = Math.cos(ang) * spd;
            slot.vy = 2.2 + Math.random() * 2.6;
            slot.vz = Math.sin(ang) * spd;
            slot.life = 0.42;
            slot.maxLife = 0.42;
            slot.active = true;
        }
    }

    const maxEmbers = 76;
    const emberPositions = new Float32Array(maxEmbers * 3);
    for (let i = 0; i < maxEmbers; i++) {
        emberPositions[i * 3] = (Math.random() - 0.5) * 16;
        emberPositions[i * 3 + 1] = 0.6 + Math.random() * 9;
        emberPositions[i * 3 + 2] = -Math.random() * 110;
    }
    const emberGeo = new THREE.BufferGeometry();
    emberGeo.setAttribute("position", new THREE.BufferAttribute(emberPositions, 3));
    scene.add(new THREE.Points(emberGeo, new THREE.PointsMaterial({ color: 0xFFB84D, size: 0.25, transparent: true, opacity: 0.85, blending: THREE.AdditiveBlending, depthWrite: false })));

    // =========================================================================
    //  Fair Wave Generator (with Sasanian Trains + Safe Lane Guarantee)
    // =========================================================================
    function spawnWave() {
        const diff = DIFFICULTY_PRESETS[currentDiff];
        const lanes = [0, 1, 2];
        // Prevent overlapping spawns into lanes already occupied by a train near the spawn zone
        const blockedTrainLanes = new Set();
        for (let i = 0; i < activeTrains.length; i++) {
            const tr = activeTrains[i];
            if (tr.mesh.position.z + tr.backZ < -118) blockedTrainLanes.add(tr.lane);
        }
        const freeLanes = lanes.filter((l) => !blockedTrainLanes.has(l));
        if (freeLanes.length === 0) return;
        const safeLane = freeLanes[Math.floor(Math.random() * freeLanes.length)];

        // Spawn oncoming Sasanian Train cleanly without blocking safeLane
        const trainAllowed = activeTrains.length < 2 && distance > 60 && freeLanes.length >= 2;
        if (trainAllowed && Math.random() < diff.trainChance) {
            const trainLanes = freeLanes.filter((l) => l !== safeLane);
            const tLane = trainLanes[Math.floor(Math.random() * trainLanes.length)];
            createSasanianTrain(tLane, currentDiff === "hard" && Math.random() < 0.5 ? 2 : 1);
            // Put coin ribbon on safe lane so player reads the dodge instantly
            for (let i = 0; i < 4; i++) createCoin(safeLane, -160 - i * 3.0, 1.05);
            return;
        }

        const obsCount = Math.random() < (currentDiff === "hard" ? 0.62 : 0.42) ? 2 : 1;
        const candidates = freeLanes.filter((l) => l !== safeLane);
        if (candidates.length === 0) {
            for (let i = 0; i < 4; i++) createCoin(safeLane, -168 - i * 2.8, 1.05);
            return;
        }
        const chosen = obsCount === 1 ? [candidates[Math.floor(Math.random() * candidates.length)]] : candidates;

        const types = ["column", "firebowl", "shield", "arch"];
        chosen.forEach((laneIdx) => {
            const type = types[Math.floor(Math.random() * types.length)];
            createObstacle(type, laneIdx);
            if ((type === "firebowl" || type === "shield") && Math.random() < 0.55) {
                createCoin(laneIdx, -168, 2.45);
            }
        });

        if (Math.random() < 0.14) {
            const puTypes = ["magnet", "shield", "double"];
            createPowerup(puTypes[Math.floor(Math.random() * puTypes.length)], safeLane, -168);
        } else if (Math.random() < 0.85) {
            const count = 3 + Math.floor(Math.random() * 3);
            for (let i = 0; i < count; i++) createCoin(safeLane, -168 - i * 2.8, 1.05);
        }
    }

    // =========================================================================
    //  Quality, Difficulty & Resize
    // =========================================================================
    function applyQuality(q) {
        if (!QUALITY_PRESETS[q]) return;
        currentQuality = q; dynamicDprScale = 1.0; govLowStreak = 0; saveQuality(q);
        const cfg = QUALITY_PRESETS[q];
        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, cfg.maxDpr));
        renderer.setSize(window.innerWidth, window.innerHeight, false);
        renderer.shadowMap.enabled = false;
        sunLight.castShadow = false;
        // Shadow map disabled in v9.0 (grounded contact shadows used instead for 2x FPS)
        scene.fog.near = cfg.fogNear;
        scene.fog.far = cfg.fogFar;
        qualityBtns.forEach((b) => b.classList.toggle("active", b.dataset.quality === q));
    }

    function applyDifficulty(d) {
        if (!DIFFICULTY_PRESETS[d]) return;
        currentDiff = d;
        localStorage.setItem("pr3d_diff", d);
        diffBtns.forEach((b) => b.classList.toggle("active", b.dataset.diff === d));
        hudDiffText.textContent = DIFFICULTY_PRESETS[d].label;
        hudDiffPill.classList.toggle("easy", d === "easy");
    }

    function resize() {
        const w = window.innerWidth, h = window.innerHeight;
        camera.aspect = w / h; camera.updateProjectionMatrix();
        const cfg = QUALITY_PRESETS[currentQuality];
        const baseDpr = Math.min(window.devicePixelRatio || 1, cfg.maxDpr);
        const effDpr = Math.max(Math.min(baseDpr, cfg.minDprFloor), baseDpr * dynamicDprScale);
        renderer.setPixelRatio(effDpr);
        renderer.setSize(w, h, false);
        speedCanvas.width = w; speedCanvas.height = h;
    }
    window.addEventListener("resize", resize);

    // =========================================================================
    //  Controls (Swipe + Keyboard)
    // =========================================================================
    function moveLeft() { if (state === "playing" && !stumbleActive && targetLane > 0) { targetLane--; laneBank = -0.45; playSfx("lane", 0.55); } }
    function moveRight() { if (state === "playing" && !stumbleActive && targetLane < 2) { targetLane++; laneBank = 0.45; playSfx("lane", 0.55); } }
    function doJump() { if (state === "playing" && !stumbleActive && !isJumping) { isJumping = true; isSliding = false; slideTimer = 0; playerVelY = 15.6; squashY = 1.22; playSfx("jump", 0.6); } }
    function doSlide() { if (state === "playing" && !stumbleActive) { if (isJumping) playerVelY = -27; isSliding = true; slideTimer = 0.46; squashY = 0.64; playSfx("slide", 0.62); } }

    let touchStartX = 0, touchStartY = 0, touchHandled = false;
    canvas.addEventListener("touchstart", (e) => {
        if (!e.touches.length) return;
        touchStartX = e.touches[0].clientX; touchStartY = e.touches[0].clientY; touchHandled = false;
    }, { passive: true });
    canvas.addEventListener("touchmove", (e) => {
        if (touchHandled || state !== "playing" || !e.touches.length) return;
        const dx = e.touches[0].clientX - touchStartX, dy = e.touches[0].clientY - touchStartY;
        if (Math.abs(dx) > 24 || Math.abs(dy) > 24) {
            if (Math.abs(dx) > Math.abs(dy)) (dx > 0 ? moveRight() : moveLeft());
            else (dy < 0 ? doJump() : doSlide());
            touchHandled = true;
        }
    }, { passive: true });

    window.addEventListener("keydown", (e) => {
        if (state === "playing") {
            if (e.key === "ArrowLeft" || e.key === "a" || e.key === "A") moveLeft();
            else if (e.key === "ArrowRight" || e.key === "d" || e.key === "D") moveRight();
            else if (e.key === "ArrowUp" || e.key === "w" || e.key === "W" || e.key === " ") doJump();
            else if (e.key === "ArrowDown" || e.key === "s" || e.key === "S") doSlide();
            else if (e.key === "Escape" || e.key === "p" || e.key === "P") pauseGame();
        } else if (state === "paused" && (e.key === "Escape" || e.key === "p" || e.key === "P")) {
            resumeGame();
        }
    });

    // =========================================================================
    //  State Transitions & Complete Bug-Free Reset
    // =========================================================================
    function clearEntities() {
        activeObstacles.forEach((o) => scene.remove(o.mesh)); activeObstacles = [];
        activeTrains.forEach((t) => scene.remove(t.mesh)); activeTrains = [];
        activeCoins.forEach((c) => scene.remove(c.mesh)); activeCoins = [];
        activePowerups.forEach((p) => scene.remove(p.mesh)); activePowerups = [];
        for (let i = 0; i < particleBursts.length; i++) { particleBursts[i].active = false; particleBursts[i].life = 0; particleBursts[i].mesh.visible = false; }
        for (let i = 0; i < dustParticles.length; i++) { dustParticles[i].active = false; dustParticles[i].life = 0; dustParticles[i].mesh.visible = false; }
        for (let i = 0; i < shockRings.length; i++) { shockRings[i].active = false; shockRings[i].life = 0; shockRings[i].mesh.visible = false; }
    }

    function updateStartBanner() {
        bestScore = loadBestScore(); totalCoins = loadTotalCoins();
        startBestEl.textContent = toFa(bestScore);
        startTotalCoinsEl.textContent = toFa(totalCoins);
    }

    function updateHud() {
        hudScoreEl.textContent = toFa(score);
        hudBestEl.textContent = toFa(Math.max(bestScore, Math.floor(score)));
        hudCoinsEl.textContent = toFa(runCoins);

        if (comboCount >= 2 && comboTimer > 0) {
            comboPillEl.classList.remove("hidden");
            hudComboEl.textContent = `×${toFa(Math.min(8, 1 + Math.floor(comboCount / 4)))}`;
        } else comboPillEl.classList.add("hidden");

        puMagnetEl.classList.toggle("hidden", magnetTimer <= 0);
        if (magnetTimer > 0) puMagnetFill.style.width = `${(magnetTimer / POWERUP_DURATIONS.magnet) * 100}%`;
        puShieldEl.classList.toggle("hidden", shieldTimer <= 0);
        if (shieldTimer > 0) puShieldFill.style.width = `${(shieldTimer / POWERUP_DURATIONS.shield) * 100}%`;
        puDoubleEl.classList.toggle("hidden", doubleTimer <= 0);
        if (doubleTimer > 0) puDoubleFill.style.width = `${(doubleTimer / POWERUP_DURATIONS.double) * 100}%`;

        trainWarningEl.classList.toggle("hidden", !activeTrains.some((t) => t.mesh.position.z < -20 && t.mesh.position.z > -165));
    }

    function resetRunState() {
        clearEntities();
        const diff = DIFFICULTY_PRESETS[currentDiff];
        score = 0; distance = 0; runCoins = 0; speed = diff.baseSpeed;
        shakePower = 0; slowMoTimer = 0; stumbleActive = false; crashTimer = 0;
        comboCount = 0; comboTimer = 0;
        magnetTimer = 0; shieldTimer = 0; doubleTimer = 0;
        spawnDistAccum = 0; nextWaveSpacing = diff.waveBase;
        targetLane = 1; playerX = 0; playerY = 0; playerVelY = 0;
        isJumping = false; isSliding = false; slideTimer = 0;
        laneBank = 0; squashY = 1; cameraDip = 0; footstepTimer = 0;
        player.root.position.set(0, 0, 0); player.root.rotation.set(0, 0, 0);
        player.bodyPivot.position.set(0, 0, 0); player.bodyPivot.rotation.set(0, 0, 0); player.bodyPivot.scale.set(1, 1, 1);
        player.shieldAura.visible = false;
        player.torsoGroup.rotation.set(0, 0, 0);
        player.legL.rotation.set(0, 0, 0); player.kneeL.rotation.set(0, 0, 0);
        player.legR.rotation.set(0, 0, 0); player.kneeR.rotation.set(0, 0, 0);
        player.armL.rotation.set(0, 0, 0); player.elbowL.rotation.set(0, 0, 0);
        player.armR.rotation.set(0, 0, 0); player.elbowR.rotation.set(0, 0, 0);
        if (speedCtx) speedCtx.clearRect(0, 0, speedCanvas.width, speedCanvas.height);
        if (hitVignetteEl) hitVignetteEl.style.opacity = "0";
        trainWarningEl.classList.add("hidden");
        updateHud();
    }

    function startGame() {
        resetRunState(); state = "playing";
        startScreen.classList.add("hidden"); pauseScreen.classList.add("hidden"); gameOverScreen.classList.add("hidden");
        hudEl.classList.remove("hidden");
        startBgMusic(); lastFrameTime = performance.now();
    }
    function pauseGame() { if (state === "playing") { state = "paused"; bgMusic.pause(); pauseScreen.classList.remove("hidden"); } }
    function resumeGame() { if (state === "paused") { state = "playing"; pauseScreen.classList.add("hidden"); startBgMusic(); lastFrameTime = performance.now(); } }
    function goHome() {
        resetRunState(); bgMusic.pause(); state = "menu";
        hudEl.classList.add("hidden"); pauseScreen.classList.add("hidden"); gameOverScreen.classList.add("hidden");
        startScreen.classList.remove("hidden"); updateStartBanner();
    }
    function finishGameOver() {
        state = "gameover"; bgMusic.pause(); hudEl.classList.add("hidden"); trainWarningEl.classList.add("hidden");
        const finalScore = Math.floor(score);
        const isNew = finalScore > bestScore;
        if (isNew) { bestScore = finalScore; saveBestScore(bestScore); }
        addTotalCoins(runCoins);
        goScoreEl.textContent = toFa(finalScore); goBestEl.textContent = toFa(bestScore); goCoinsEl.textContent = toFa(runCoins);
        goBadgeEl.classList.toggle("hidden", !isNew);
        gameOverScreen.classList.remove("hidden");
    }

    btnStart.addEventListener("click", startGame);
    btnPause.addEventListener("click", pauseGame);
    btnResume.addEventListener("click", resumeGame);
    btnPauseHome.addEventListener("click", goHome);
    btnRestart.addEventListener("click", startGame);
    btnHome.addEventListener("click", goHome);
    btnFpsToggle.addEventListener("click", () => { debugMode = (debugMode + 1) % 3; if (debugMode === 0) fpsBadgeEl.textContent = "FPS"; });
    qualityBtns.forEach((b) => b.addEventListener("click", () => applyQuality(b.dataset.quality)));
    diffBtns.forEach((b) => b.addEventListener("click", () => applyDifficulty(b.dataset.diff)));

    window.onAndroidPause = () => { if (state === "playing") pauseGame(); bgMusic.pause(); introAudio.pause(); };
    window.onAndroidResume = () => { lastFrameTime = performance.now(); if (state === "playing" && !isMuted) bgMusic.play().catch(() => {}); };
    window.onAndroidBack = () => {
        if (state === "playing") { pauseGame(); return true; }
        if (state === "paused") { resumeGame(); return true; }
        if (state === "gameover") { goHome(); return true; }
        return false;
    };

    // WebGL context loss safety
    canvas.addEventListener("webglcontextlost", (e) => { e.preventDefault(); }, false);

    function drawSpeedLines(intensity) {
        const w = speedCanvas.width, h = speedCanvas.height;
        speedCtx.clearRect(0, 0, w, h);
        if (intensity <= 0.05 || state !== "playing") return;
        speedCtx.save();
        speedCtx.strokeStyle = `rgba(255, 232, 165, ${Math.min(0.32, intensity * 0.32)})`;
        speedCtx.lineWidth = 1.6;
        const count = Math.floor(8 + intensity * 14);
        for (let i = 0; i < count; i++) {
            const side = i % 2 === 0 ? 0 : w;
            const y = ((i * 71 + timeElapsed * 440) % h);
            const len = 36 + intensity * 72;
            speedCtx.beginPath(); speedCtx.moveTo(side, y); speedCtx.lineTo(side === 0 ? len : w - len, y + 6); speedCtx.stroke();
        }
        speedCtx.restore();
    }

    // =========================================================================
    //  Main Loop
    // =========================================================================
    let lastFrameTime = performance.now();

    function animate(now) {
        requestAnimationFrame(animate);
        frameCount++;
        const rawDt = Math.min(0.04, Math.max(0.001, (now - lastFrameTime) / 1000));
        lastFrameTime = now;
        let dt = rawDt;
        if (slowMoTimer > 0) { slowMoTimer -= rawDt; dt = rawDt * 0.36; }

        fpsFrames++; fpsAccum += rawDt;
        if (fpsAccum >= 0.4) {
            fpsValue = Math.round(fpsFrames / fpsAccum); fpsFrames = 0; fpsAccum = 0;
            if (debugMode === 1) fpsBadgeEl.textContent = `${fpsValue} FPS`;
            else if (debugMode === 2) fpsBadgeEl.textContent = `${fpsValue}F | ${renderer.info.render.calls}DC`;
        }

        // Lightweight thermal-aware check (at most once every 12 seconds on API >= 30)
        if (state === "playing" && bridge && typeof bridge.getThermalHeadroom === "function") {
            thermalTimer += rawDt;
            if (thermalTimer >= 12.0) {
                thermalTimer = 0;
                try {
                    const th = bridge.getThermalHeadroom();
                    if (th > 0.88 && dynamicDprScale > 0.86) {
                        dynamicDprScale = Math.max(0.86, dynamicDprScale - 0.07);
                        const cfgTh = QUALITY_PRESETS[currentQuality];
                        const baseDpr = Math.min(window.devicePixelRatio || 1, cfgTh.maxDpr);
                        renderer.setPixelRatio(Math.max(Math.min(baseDpr, cfgTh.minDprFloor), baseDpr * dynamicDprScale));
                        renderer.setSize(window.innerWidth, window.innerHeight, false);
                    }
                } catch (_) {}
            }
        }
        // Gentle Crisp Adaptive DPR Governor (never drops below crisp minDprFloor!)
        if (state === "playing") {
            govFrames++; govTimer += rawDt;
            if (govTimer >= 1.5) {
                const avgFps = govFrames / govTimer;
                govFrames = 0; govTimer = 0;
                const cfgNow = QUALITY_PRESETS[currentQuality];
                const baseDpr = Math.min(window.devicePixelRatio || 1, cfgNow.maxDpr);
                const floorDpr = Math.min(baseDpr, cfgNow.minDprFloor);
                if (avgFps < 46) {
                    govLowStreak++;
                    if (govLowStreak >= 2 && dynamicDprScale > 0.86) {
                        dynamicDprScale = Math.max(0.86, dynamicDprScale - 0.07);
                        renderer.setPixelRatio(Math.max(floorDpr, baseDpr * dynamicDprScale));
                        renderer.setSize(window.innerWidth, window.innerHeight, false);
                        govLowStreak = 0;
                    }
                } else {
                    govLowStreak = 0;
                    if (avgFps > 56 && dynamicDprScale < 1.0) {
                        dynamicDprScale = Math.min(1.0, dynamicDprScale + 0.05);
                        renderer.setPixelRatio(Math.min(baseDpr, baseDpr * dynamicDprScale));
                        renderer.setSize(window.innerWidth, window.innerHeight, false);
                    }
                }
            }
        }

        const cfg = QUALITY_PRESETS[currentQuality];
        const diff = DIFFICULTY_PRESETS[currentDiff];
        if (state !== "paused") timeElapsed += dt;
        if (cloudMesh && state !== "paused") cloudMesh.rotation.y += dt * 0.007;

        // Throttled + distance-culled vertex wave animations (Astra realtime.md hysteresis)
        if (state !== "paused" && (frameCount & 1) === 0) {
            for (let b = 0; b < animatedFlags.length; b++) {
                const fl = animatedFlags[b];
                const wz = fl.mesh.parent ? (fl.mesh.parent.position.z + fl.mesh.position.z) : fl.mesh.position.z;
                if (wz < -92 || wz > 18) continue;
                const pos = fl.mesh.geometry.attributes.position, arr = pos.array, base = fl.basePos;
                for (let i = 0; i < arr.length; i += 3) {
                    const y = base[i + 1];
                    arr[i + 2] = base[i + 2] + Math.sin(timeElapsed * 4.2 + y * 1.9 + fl.phase) * 0.2 * Math.max(0, (1.6 - y) / 3.2);
                }
                pos.needsUpdate = true;
            }
            const cp = player.cape.geometry.attributes.position, ca = cp.array, cb = player.capeBase;
            const ws = state === "playing" ? (6 + speed * 0.22) : 2.6;
            for (let i = 0; i < ca.length; i += 3) {
                const y = cb[i + 1];
                ca[i + 2] = cb[i + 2] + Math.sin(timeElapsed * ws + y * 4.5) * 0.16 * Math.max(0, (0.55 - y) / 1.1);
            }
            cp.needsUpdate = true;
        }

        const ePos = emberGeo.attributes.position.array;
        for (let i = 0; i < Math.min(maxEmbers, cfg.embers); i++) {
            ePos[i * 3 + 1] += dt * (1.1 + (i % 5) * 0.3);
            if (state === "playing") ePos[i * 3 + 2] += dt * speed * 0.52;
            if (ePos[i * 3 + 1] > 10) ePos[i * 3 + 1] = 0.5;
            if (ePos[i * 3 + 2] > 14) ePos[i * 3 + 2] = -110;
        }
        emberGeo.attributes.position.needsUpdate = true;

        if (state === "intro" || state === "menu") {
            camera.position.x = Math.sin(timeElapsed * 0.28) * 1.4;
            camera.position.y = 4.65 + Math.sin(timeElapsed * 0.48) * 0.22;
            camera.position.z = 9.4;
            camera.lookAt(0, 2.2, -20);
            player.bodyPivot.position.y = Math.sin(timeElapsed * 2.1) * 0.04;
            renderer.render(scene, camera);
            return;
        }

        if (state === "playing") {
            const activeSpeed = stumbleActive ? speed * 0.16 : speed;
            for (let i = 0; i < trackSegments.length; i++) {
                trackSegments[i].position.z += activeSpeed * dt;
                if (trackSegments[i].position.z > 30) trackSegments[i].position.z -= SEGMENT_LEN * SEGMENT_COUNT;
            }

            if (!stumbleActive) {
                if (magnetTimer > 0) magnetTimer = Math.max(0, magnetTimer - rawDt);
                if (shieldTimer > 0) shieldTimer = Math.max(0, shieldTimer - rawDt);
                if (doubleTimer > 0) doubleTimer = Math.max(0, doubleTimer - rawDt);
                if (comboTimer > 0) { comboTimer -= rawDt; if (comboTimer <= 0) comboCount = 0; }
                player.shieldAura.visible = shieldTimer > 0;
                if (shieldTimer > 0) player.shieldAura.rotation.y += rawDt * 1.6;

                const scoreMult = diff.scoreMult * (doubleTimer > 0 ? 2 : 1) * (comboCount >= 4 ? Math.min(4, 1 + Math.floor(comboCount / 4) * 0.5) : 1);
                speed = Math.min(diff.topSpeed, speed + dt * diff.ramp);
                distance += activeSpeed * dt;
                score += activeSpeed * dt * 0.72 * scoreMult;

                playerX += (LANES[targetLane] - playerX) * (1 - Math.exp(-20 * dt));
                laneBank += (0 - laneBank) * (1 - Math.exp(-11 * dt));

                if (isJumping) {
                    playerY += playerVelY * dt;
                    playerVelY -= 46.0 * dt;
                    if (playerY <= 0) { playerY = 0; playerVelY = 0; isJumping = false; squashY = 0.78; cameraDip = -0.35; spawnDust(3); playSfx("footstep", 0.5); }
                }
                cameraDip += (0 - cameraDip) * Math.min(1, dt * 10);
                if (isSliding) { slideTimer -= dt; if (slideTimer <= 0) isSliding = false; }
                squashY += (1 - squashY) * Math.min(1, dt * 12);

                const stride = timeElapsed * (13.8 + speed * 0.28);
                if (isSliding) {
                    player.bodyPivot.rotation.x = 1.02; player.bodyPivot.position.y = -0.48;
                    player.torsoGroup.rotation.y = 0;
                    player.legL.rotation.x = -0.55; player.kneeL.rotation.x = 0.85;
                    player.legR.rotation.x = -0.25; player.kneeR.rotation.x = 0.35;
                    player.armL.rotation.x = -0.42; player.elbowL.rotation.x = -0.65;
                    player.armR.rotation.x = 0.22;  player.elbowR.rotation.x = -0.45;
                } else if (isJumping) {
                    player.bodyPivot.rotation.x = -0.18; player.bodyPivot.position.y = 0;
                    player.torsoGroup.rotation.y = 0;
                    player.legL.rotation.x = -0.85; player.kneeL.rotation.x = 1.15;
                    player.legR.rotation.x = 0.35;  player.kneeR.rotation.x = 0.45;
                    player.armL.rotation.x = -0.62; player.elbowL.rotation.x = -0.85;
                    player.armR.rotation.x = 0.35;  player.elbowR.rotation.x = -0.55;
                } else {
                    const sL = Math.sin(stride);
                    const sR = -sL;
                    player.bodyPivot.rotation.x = 0.14;
                    player.bodyPivot.position.y = Math.abs(Math.sin(stride)) * 0.12;
                    // Subtle athletic torso counter-twist
                    player.torsoGroup.rotation.y = sL * 0.13;
                    // Hip swing + realistic backward knee flexion on recovery phase!
                    player.legL.rotation.x = sL * 0.88;
                    player.kneeL.rotation.x = Math.max(0.08, -sL * 1.12 + 0.22);
                    player.legR.rotation.x = sR * 0.88;
                    player.kneeR.rotation.x = Math.max(0.08, -sR * 1.12 + 0.22);
                    // Opposite arm pump + natural elbow flexion!
                    player.armL.rotation.x = sR * 0.72;
                    player.elbowL.rotation.x = -0.82 - Math.max(0, sL) * 0.45;
                    player.armR.rotation.x = sL * 0.46;
                    player.elbowR.rotation.x = -0.68 - Math.max(0, sR) * 0.28;
                    footstepTimer -= dt;
                    if (footstepTimer <= 0) { footstepTimer = Math.max(0.15, 0.29 - speed * 0.0025); playSfx("footstep", 0.2); }
                }

                player.bodyPivot.scale.set(1 / Math.sqrt(squashY), squashY, 1 / Math.sqrt(squashY));
                player.root.position.set(playerX, playerY, 0);
                player.root.rotation.z = -laneBank;
                player.shadowDisc.position.set(playerX, 0.042, 0);
                const ss = Math.max(0.4, 1 - playerY * 0.18); player.shadowDisc.scale.set(ss, ss, 1);

                if (!isJumping) { dustSpawnTimer -= dt; if (dustSpawnTimer <= 0) { dustSpawnTimer = cfg.dustRate; spawnDust(1); } }

                spawnDistAccum += activeSpeed * dt;
                if (spawnDistAccum >= nextWaveSpacing) {
                    spawnDistAccum = 0;
                    nextWaveSpacing = Math.max(diff.waveMin, diff.waveBase - speed * 0.14 + (Math.random() - 0.5) * 3.5);
                    spawnWave();
                }
                if ((frameCount & 3) === 0) updateHud();
            } else {
                crashTimer -= rawDt;
                if (playerY > 0) { playerY = Math.max(0, playerY - 14.0 * rawDt); player.root.position.y = playerY; }
                player.bodyPivot.rotation.x = Math.min(1.45, player.bodyPivot.rotation.x + dt * 6);
                if (crashTimer <= 0) finishGameOver();
            }

            const pHalfW = 0.34, pMinY = playerY, pMaxY = playerY + (isSliding ? 0.9 : 2.0);

            // Update oncoming Sasanian Trains
            for (let i = activeTrains.length - 1; i >= 0; i--) {
                const tr = activeTrains[i];
                const tSpeed = activeSpeed + tr.extraSpeed;
                tr.mesh.position.z += tSpeed * dt;
                for (let w = 0; w < tr.wheels.length; w++) tr.wheels[w].rotation.x += tSpeed * dt * 0.9;

                if (!stumbleActive) {
                    const frontWorld = tr.mesh.position.z + tr.frontZ;
                    const backWorld = tr.mesh.position.z + tr.backZ;
                    if (frontWorld > -0.4 && backWorld < 0.4 && Math.abs(playerX - tr.mesh.position.x) < 1.15 && pMaxY > 0 && pMinY < 3.4) {
                        if (shieldTimer > 0) {
                            shieldTimer = 0; player.shieldAura.visible = false;
                            shakePower = 0.6; slowMoTimer = 0.24;
                            spawnBurst(tr.mesh.position, 0x4FD1C5, 20);
                            playSfx("powerup", 0.75, 0.7);
                            scene.remove(tr.mesh); activeTrains.splice(i, 1); continue;
                        } else {
                            stumbleActive = true; crashTimer = 0.62; slowMoTimer = 0.28; shakePower = 0.9;
                            if (hitVignetteEl) { hitVignetteEl.style.opacity = "0.9"; setTimeout(() => { hitVignetteEl.style.opacity = "0"; }, 280); }
                            playSfx("crash", 0.92);
                        }
                    }
                }
                if (tr.mesh.position.z + tr.backZ > 18) { scene.remove(tr.mesh); activeTrains.splice(i, 1); }
            }

            // Update standard obstacles
            for (let i = activeObstacles.length - 1; i >= 0; i--) {
                const o = activeObstacles[i];
                o.mesh.position.z += activeSpeed * dt;
                if (o.isFire && o.flameSprite) {
                    const fl = 0.9 + Math.sin(timeElapsed * 18 + i) * 0.14;
                    o.flameSprite.scale.set(1.65 * fl, 1.9 * fl, 1);
                    // Pure additive flame sprite glow (0 PointLight cost)
                }
                if (!stumbleActive && Math.abs(o.mesh.position.z) < (o.hitHalfZ + 0.34)) {
                    if (Math.abs(playerX - o.mesh.position.x) < (o.hitHalfW + pHalfW) && pMaxY > o.hitMinY && pMinY < o.hitMaxY) {
                        if (shieldTimer > 0) {
                            shieldTimer = 0; player.shieldAura.visible = false; shakePower = 0.5; slowMoTimer = 0.2;
                            spawnBurst(o.mesh.position, 0x4FD1C5, 16); playSfx("powerup", 0.72, 0.72);
                            scene.remove(o.mesh); activeObstacles.splice(i, 1); continue;
                        } else {
                            stumbleActive = true; crashTimer = 0.62; slowMoTimer = 0.28; shakePower = 0.85;
                            if (hitVignetteEl) { hitVignetteEl.style.opacity = "0.9"; setTimeout(() => { hitVignetteEl.style.opacity = "0"; }, 280); }
                            playSfx("crash", 0.9);
                        }
                    }
                }
                if (o.mesh.position.z > 15) { scene.remove(o.mesh); activeObstacles.splice(i, 1); }
            }

            // Update coins
            for (let i = activeCoins.length - 1; i >= 0; i--) {
                const c = activeCoins[i];
                c.mesh.position.z += activeSpeed * dt;
                c.mesh.rotation.y += dt * 4.2;
                if (magnetTimer > 0 && !c.collected && c.mesh.position.z > -20 && c.mesh.position.z < 3) {
                    c.mesh.position.x += (playerX - c.mesh.position.x) * Math.min(1, dt * 13);
                    c.mesh.position.y += ((playerY + 1.1) - c.mesh.position.y) * Math.min(1, dt * 13);
                }
                if (!c.collected && !stumbleActive && Math.abs(c.mesh.position.z) < 1.25 && Math.abs(playerX - c.mesh.position.x) < 1.15 && Math.abs((playerY + 1.0) - c.mesh.position.y) < 1.55) {
                    c.collected = true; runCoins += 1; comboCount += 1; comboTimer = 2.6;
                    score += 18 * diff.scoreMult * (doubleTimer > 0 ? 2 : 1);
                    playSfx("coin", 0.65, Math.min(1.45, 0.96 + comboCount * 0.035));
                    spawnBurst(c.mesh.position, 0xFFE57F, 7);
                    spawnShockRing(c.mesh.position, 0xFFE57F);
                    scene.remove(c.mesh); activeCoins.splice(i, 1); continue;
                }
                if (c.mesh.position.z > 15) { scene.remove(c.mesh); activeCoins.splice(i, 1); }
            }

            // Update powerups
            for (let i = activePowerups.length - 1; i >= 0; i--) {
                const p = activePowerups[i];
                p.mesh.position.z += activeSpeed * dt;
                p.core.rotation.y += dt * 2.8; p.ring.rotation.x += dt * 2.2;
                p.mesh.position.y = 1.35 + Math.sin(timeElapsed * 4.5 + p.phase) * 0.2;
                if (!stumbleActive && Math.abs(p.mesh.position.z) < 1.25 && Math.abs(playerX - p.mesh.position.x) < 1.15) {
                    if (p.type === "magnet") magnetTimer = POWERUP_DURATIONS.magnet;
                    else if (p.type === "shield") shieldTimer = POWERUP_DURATIONS.shield;
                    else if (p.type === "double") doubleTimer = POWERUP_DURATIONS.double;
                    spawnBurst(p.mesh.position, p.type === "shield" ? 0x4FD1C5 : 0xFFE066, 14);
                    spawnShockRing(p.mesh.position, p.type === "shield" ? 0x4FD1C5 : 0xFFE066);
                    playSfx("powerup", 0.8);
                    scene.remove(p.mesh); activePowerups.splice(i, 1); continue;
                }
                if (p.mesh.position.z > 15) { scene.remove(p.mesh); activePowerups.splice(i, 1); }
            }
        }

        // Pooled Dust, Shock Rings & Particle Bursts (0 alloc, 0 dispose in hot loop!)
        for (let i = 0; i < dustParticles.length; i++) {
            const d = dustParticles[i];
            if (!d.active) continue;
            d.life -= rawDt;
            if (d.life <= 0) { d.active = false; d.mesh.visible = false; }
            else {
                d.mesh.position.y += d.vy * rawDt;
                d.mesh.position.x += d.vx * rawDt;
                d.mesh.position.z += speed * 0.28 * rawDt;
                d.mesh.material.opacity = (d.life / d.maxLife) * 0.52;
                d.mesh.scale.multiplyScalar(1 + rawDt * 1.4);
            }
        }
        for (let i = 0; i < shockRings.length; i++) {
            const sr = shockRings[i];
            if (!sr.active) continue;
            sr.life -= rawDt;
            if (sr.life <= 0) { sr.active = false; sr.mesh.visible = false; }
            else {
                const t = sr.life / sr.maxLife;
                sr.mesh.scale.setScalar(1.0 + (1.0 - t) * 3.4);
                sr.mesh.material.opacity = t;
            }
        }
        for (let i = 0; i < particleBursts.length; i++) {
            const p = particleBursts[i];
            if (!p.active) continue;
            p.life -= rawDt;
            if (p.life <= 0) { p.active = false; p.mesh.visible = false; }
            else {
                p.mesh.position.x += p.vx * rawDt;
                p.mesh.position.y += p.vy * rawDt;
                p.mesh.position.z += p.vz * rawDt;
                p.vy -= 10.2 * rawDt;
                p.mesh.material.opacity = p.life / p.maxLife;
            }
        }

        // Astra motion.md exponential smoothing + lazy projection update
        const expAlpha = (k) => 1 - Math.exp(-k * rawDt);
        const targetFov = 63 + Math.max(0, (speed - diff.baseSpeed) * 0.34);
        const nextFov = camera.fov + (targetFov - camera.fov) * expAlpha(4.5);
        if (Math.abs(nextFov - camera.fov) > 0.02) {
            camera.fov = nextFov;
            camera.updateProjectionMatrix();
        }
        shakePower = Math.max(0, shakePower - rawDt * 2.1);
        const camAlpha = expAlpha(7.0);
        camera.position.x += (playerX * 0.50 + (Math.random() - 0.5) * shakePower - camera.position.x) * camAlpha;
        camera.position.y += (4.85 + playerY * 0.24 + cameraDip + (Math.random() - 0.5) * shakePower - camera.position.y) * camAlpha;
        camera.position.z = 9.7;
        camera.lookAt(playerX * 0.26, 2.0 + playerY * 0.14, -18);

        renderer.render(scene, camera);
        drawSpeedLines(Math.max(0, (speed - (diff.baseSpeed + 5)) / 24));
    }

    syncMuteUi();
    applyQuality(currentQuality);
    applyDifficulty(currentDiff);
    resize();
    requestAnimationFrame(animate);
})();
