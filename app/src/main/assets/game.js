(() => {
    "use strict";

    // =========================================================================
    //  Persian Runner 3D — Ultra Edition (دونده پارسی — نسخه اولترا)
    //  Offline Three.js r147 + Baked High-Res PBR Maps + Persian Audio Pack
    // =========================================================================

    const LANES = [-2.5, 0, 2.5];
    const TRACK_WIDTH = 9.4;
    const SEGMENT_LEN = 26;
    const SEGMENT_COUNT = 8;

    const QUALITY_PRESETS = {
        high:      { maxDpr: 1.5,  shadowSize: 1024, shadows: true, fogDensity: 0.0088, dustRate: 0.09, embers: 36, pointLights: 1 },
        ultra:     { maxDpr: 1.75, shadowSize: 1024, shadows: true, fogDensity: 0.0076, dustRate: 0.065, embers: 54, pointLights: 1 },
        cinematic: { maxDpr: 2.0,  shadowSize: 2048, shadows: true, fogDensity: 0.0068, dustRate: 0.045, embers: 80, pointLights: 2 }
    };

    const POWERUP_DURATIONS = {
        magnet: 9.0,
        shield: 12.0,
        double: 10.0
    };

    // DOM elements
    const canvas = document.getElementById("game-canvas");
    const speedCanvas = document.getElementById("speed-overlay");
    const speedCtx = speedCanvas.getContext("2d");

    const loadingScreen = document.getElementById("screen-loading");
    const loadingBar = document.getElementById("loading-bar");
    const loadingPct = document.getElementById("loading-pct");

    const hudEl = document.getElementById("hud");
    const hudScoreEl = document.getElementById("hud-score");
    const hudBestEl = document.getElementById("hud-best");
    const hudCoinsEl = document.getElementById("hud-coins");
    const comboPillEl = document.getElementById("combo-pill");
    const hudComboEl = document.getElementById("hud-combo");
    const fpsBadgeEl = document.getElementById("fps-badge");

    const puMagnetEl = document.getElementById("pu-magnet");
    const puMagnetFill = document.getElementById("pu-magnet-fill");
    const puShieldEl = document.getElementById("pu-shield");
    const puShieldFill = document.getElementById("pu-shield-fill");
    const puDoubleEl = document.getElementById("pu-double");
    const puDoubleFill = document.getElementById("pu-double-fill");

    const startScreen = document.getElementById("screen-start");
    const pauseScreen = document.getElementById("screen-pause");
    const gameOverScreen = document.getElementById("screen-gameover");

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

    const PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹";
    function toFa(n) {
        return String(Math.floor(Math.max(0, n))).replace(/\d/g, (d) => PERSIAN_DIGITS[Number(d)]);
    }

    // Android Bridge persistence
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
        let q = localStorage.getItem("pr3d_v21_quality") || "high";
        if (bridge && typeof bridge.getQualityPreset === "function") {
            try {
                const nq = bridge.getQualityPreset();
                if (QUALITY_PRESETS[nq]) q = nq;
            } catch (_) {}
        }
        return QUALITY_PRESETS[q] ? q : "high";
    }

    function saveQuality(q) {
        localStorage.setItem("pr3d_v21_quality", q);
        if (bridge && typeof bridge.saveQualityPreset === "function") {
            try { bridge.saveQualityPreset(q); } catch (_) {}
        }
    }

    // =========================================================================
    //  Offline Persian Audio Pack (MP3 with HTML5 Audio & Web Audio fallback)
    // =========================================================================
    let isMuted = localStorage.getItem("pr3d_muted") === "1";

    const bgMusic = new Audio("audio/bg_persian_loop.mp3");
    bgMusic.loop = true;
    bgMusic.volume = 0.42;

    const sfxFiles = {
        coin: "audio/coin_pickup.mp3",
        footstep: "audio/footstep_stone.mp3",
        jump: "audio/jump_whoosh.mp3",
        slide: "audio/slide_scrape.mp3",
        lane: "audio/lane_swoosh.mp3",
        powerup: "audio/powerup_pickup.mp3",
        crash: "audio/crash_impact.mp3"
    };

    const sfxPools = {};
    Object.keys(sfxFiles).forEach((key) => {
        sfxPools[key] = [];
        for (let i = 0; i < 3; i++) {
            const a = new Audio(sfxFiles[key]);
            a.preload = "auto";
            sfxPools[key].push(a);
        }
    });

    function playSfx(key, volume = 0.7, playbackRate = 1.0) {
        if (isMuted) return;
        const pool = sfxPools[key];
        if (!pool) return;
        const a = pool.find((el) => el.paused || el.ended) || pool[0];
        try {
            a.currentTime = 0;
            a.volume = Math.min(1, Math.max(0, volume));
            a.playbackRate = playbackRate;
            a.play().catch(() => {});
        } catch (_) {}
    }

    function syncMuteUi() {
        iconSoundOn.classList.toggle("hidden", isMuted);
        iconSoundOff.classList.toggle("hidden", !isMuted);
        bgMusic.muted = isMuted;
        if (isMuted) {
            bgMusic.pause();
        } else if (state === "playing") {
            bgMusic.play().catch(() => {});
        }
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

    // =========================================================================
    //  Game State
    // =========================================================================
    let state = "loading"; // "loading" | "menu" | "playing" | "paused" | "gameover"
    let currentQuality = loadQuality();
    let debugMode = 0; // 0 = off, 1 = FPS, 2 = FPS + draw calls

    let bestScore = loadBestScore();
    let totalCoins = loadTotalCoins();
    let score = 0;
    let distance = 0;
    let runCoins = 0;
    let speed = 31;
    let timeElapsed = 0;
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

    // Spawn tracking
    let spawnDistAccum = 0;
    let nextWaveSpacing = 28;
    let segmentIndexCounter = 0;

    // Collections
    let activeObstacles = [];
    let activeCoins = [];
    let activePowerups = [];
    let particleBursts = [];
    let dustParticles = [];
    let dustSpawnTimer = 0;
    let fireFlickerItems = [];
    let animatedBanners = [];
    let cloudMesh = null;

    // FPS tracking
    let fpsFrames = 0;
    let fpsAccum = 0;
    let fpsValue = 60;

    // =========================================================================
    //  Three.js Renderer, Scene & Lighting
    // =========================================================================
    const renderer = new THREE.WebGLRenderer({
        canvas,
        antialias: true,
        powerPreference: "high-performance",
        alpha: false
    });
    renderer.outputEncoding = THREE.sRGBEncoding;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.12;
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;

    const scene = new THREE.Scene();
    scene.background = new THREE.Color(0xC97C56);
    scene.fog = new THREE.FogExp2(0xDA9767, QUALITY_PRESETS[currentQuality].fogDensity);

    const camera = new THREE.PerspectiveCamera(62, window.innerWidth / window.innerHeight, 0.2, 290);
    camera.position.set(0, 4.9, 9.8);
    camera.lookAt(0, 2.1, -16);

    // Key sunset light
    const hemiLight = new THREE.HemisphereLight(0xFFE7BC, 0x2F2744, 0.96);
    scene.add(hemiLight);

    const sunLight = new THREE.DirectionalLight(0xFFD596, 2.05);
    sunLight.position.set(18, 28, -22);
    sunLight.castShadow = true;
    sunLight.shadow.mapSize.width = QUALITY_PRESETS[currentQuality].shadowSize;
    sunLight.shadow.mapSize.height = QUALITY_PRESETS[currentQuality].shadowSize;
    sunLight.shadow.camera.near = 4;
    sunLight.shadow.camera.far = 68;
    sunLight.shadow.camera.left = -10;
    sunLight.shadow.camera.right = 10;
    sunLight.shadow.camera.top = 18;
    sunLight.shadow.camera.bottom = -8;
    sunLight.shadow.bias = -0.0004;
    scene.add(sunLight);

    // Rim backlight on player for crisp silhouette separation
    const rimLight = new THREE.DirectionalLight(0xFFAE52, 0.95);
    rimLight.position.set(-10, 12, -26);
    scene.add(rimLight);

    // Cool lapis fill from behind-camera
    const fillLight = new THREE.DirectionalLight(0x56A0C8, 0.48);
    fillLight.position.set(-12, 9, 20);
    scene.add(fillLight);

    // Single pooled dynamic fire altar point light (cuts mobile WebGL shader cost)
    const fireLights = [];
    for (let i = 0; i < 1; i++) {
        const pl = new THREE.PointLight(0xFF932B, 0, 16, 1.8);
        pl.position.set(0, -100, 0);
        scene.add(pl);
        fireLights.push(pl);
    }

    // =========================================================================
    //  Load Baked High-Res PBR Texture Pack
    // =========================================================================
    const loadingManager = new THREE.LoadingManager();
    const texLoader = new THREE.TextureLoader(loadingManager);
    const maxAniso = Math.min(16, renderer.capabilities.getMaxAnisotropy() || 1);

    function loadTex(url, rx = 1, ry = 1, isColor = true) {
        const t = texLoader.load(url);
        t.wrapS = THREE.RepeatWrapping;
        t.wrapT = THREE.RepeatWrapping;
        t.repeat.set(rx, ry);
        t.anisotropy = maxAniso;
        if (isColor) t.encoding = THREE.sRGBEncoding;
        return t;
    }

    function makeGlowSpriteTex(inner, mid, outer) {
        const c = document.createElement("canvas");
        c.width = 128;
        c.height = 128;
        const ctx = c.getContext("2d");
        const g = ctx.createRadialGradient(64, 64, 3, 64, 64, 62);
        g.addColorStop(0, inner);
        g.addColorStop(0.36, mid);
        g.addColorStop(1, outer);
        ctx.fillStyle = g;
        ctx.fillRect(0, 0, 128, 128);
        return new THREE.CanvasTexture(c);
    }

    function makeFlameTex() {
        const c = document.createElement("canvas");
        c.width = 128;
        c.height = 128;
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

        coinAlbedo:    loadTex("textures/coin_albedo.png", 1, 1, true),
        coinNormal:    loadTex("textures/coin_normal.png", 1, 1, false),

        bannerAlbedo:  loadTex("textures/banner_albedo.png", 1, 1, true),
        cloudLayer:    loadTex("textures/sky_cloud_layer.png", 2, 1, true),
        faravahar:     loadTex("textures/faravahar_emblem.png", 1, 1, true),

        sandAlbedo:    loadTex("textures/sand_albedo.jpg", 14, 14, true),
        sandNormal:    loadTex("textures/sand_normal.jpg", 14, 14, false),

        coinGlow:      makeGlowSpriteTex("rgba(255,248,190,0.95)", "rgba(212,175,55,0.42)", "rgba(212,175,55,0)"),
        sunGlow:       makeGlowSpriteTex("rgba(255,252,216,1)", "rgba(255,185,95,0.48)", "rgba(255,130,50,0)"),
        flame:         makeFlameTex()
    };

    // PBR Materials
    const matRoad = new THREE.MeshStandardMaterial({
        map: TEX.roadAlbedo, normalMap: TEX.roadNormal, normalScale: new THREE.Vector2(1.0, 1.0),
        roughnessMap: TEX.roadRough, roughness: 0.9, metalness: 0.1
    });
    const matColumn = new THREE.MeshStandardMaterial({
        map: TEX.colAlbedo, normalMap: TEX.colNormal, normalScale: new THREE.Vector2(1.3, 1.3),
        roughnessMap: TEX.colRough, roughness: 0.86, metalness: 0.05
    });
    const matGlazed = new THREE.MeshStandardMaterial({
        map: TEX.glazedAlbedo, normalMap: TEX.glazedNormal, normalScale: new THREE.Vector2(1.1, 1.1),
        roughnessMap: TEX.glazedRough, roughness: 0.42, metalness: 0.38
    });
    const matWall = new THREE.MeshStandardMaterial({
        map: TEX.wallAlbedo, normalMap: TEX.wallNormal, normalScale: new THREE.Vector2(1.2, 1.2),
        roughnessMap: TEX.wallRough, roughness: 0.88, metalness: 0.05
    });
    const matGold = new THREE.MeshStandardMaterial({
        map: TEX.goldAlbedo, normalMap: TEX.goldNormal, normalScale: new THREE.Vector2(0.75, 0.75),
        roughnessMap: TEX.goldRough, roughness: 0.34, metalness: 0.9,
        emissive: 0x332200, emissiveIntensity: 0.2
    });
    const matBronze = new THREE.MeshStandardMaterial({
        map: TEX.bronzeAlbedo, normalMap: TEX.bronzeNormal, normalScale: new THREE.Vector2(0.9, 0.9),
        roughness: 0.42, metalness: 0.78
    });
    const matCoinFace = new THREE.MeshStandardMaterial({
        map: TEX.coinAlbedo, normalMap: TEX.coinNormal, normalScale: new THREE.Vector2(1.2, 1.2),
        roughness: 0.24, metalness: 0.92, emissive: 0x443000, emissiveIntensity: 0.22
    });
    const matBanner = new THREE.MeshStandardMaterial({
        map: TEX.bannerAlbedo, roughness: 0.8, metalness: 0.08, side: THREE.DoubleSide
    });
    const matSand = new THREE.MeshStandardMaterial({
        map: TEX.sandAlbedo, normalMap: TEX.sandNormal, normalScale: new THREE.Vector2(0.7, 0.7),
        roughness: 0.96, metalness: 0.02
    });
    const matLimestone = new THREE.MeshStandardMaterial({ color: 0xEED9B3, roughness: 0.74, metalness: 0.04 });
    const matLapis = new THREE.MeshStandardMaterial({ color: 0x1B3A6B, roughness: 0.35, metalness: 0.35 });
    const matTurquoise = new THREE.MeshStandardMaterial({ color: 0x2E8B8B, roughness: 0.3, metalness: 0.35 });
    const matTerracotta = new THREE.MeshStandardMaterial({ color: 0x8B4513, roughness: 0.78, metalness: 0.06 });

    // Loading progress callback
    loadingManager.onProgress = (url, loaded, total) => {
        const pct = Math.min(100, Math.round((loaded / Math.max(1, total)) * 100));
        loadingBar.style.width = `${pct}%`;
        loadingPct.textContent = `${toFa(pct)}٪`;
    };

    loadingManager.onLoad = () => {
        loadingBar.style.width = "100%";
        loadingPct.textContent = "۱۰۰٪";
        try { renderer.compile(scene, camera); } catch (_) {}
        setTimeout(() => {
            loadingScreen.classList.add("hidden");
            startScreen.classList.remove("hidden");
            state = "menu";
            updateStartBanner();
        }, 220);
    };

    // Fallback safety timer in case cached textures finish before listener
    setTimeout(() => {
        if (state === "loading") {
            loadingScreen.classList.add("hidden");
            startScreen.classList.remove("hidden");
            state = "menu";
            updateStartBanner();
        }
    }, 3500);

    // =========================================================================
    //  Sky Dome, Drifting Clouds, God Rays, Zagros Mountains & Faravahar
    // =========================================================================
    function buildEnvironment() {
        const skyCanvas = document.createElement("canvas");
        skyCanvas.width = 32;
        skyCanvas.height = 512;
        const ctx = skyCanvas.getContext("2d");
        const grad = ctx.createLinearGradient(0, 0, 0, 512);
        grad.addColorStop(0.0, "#0D1D3A");
        grad.addColorStop(0.24, "#1B3A6B");
        grad.addColorStop(0.48, "#9E5650");
        grad.addColorStop(0.68, "#E08E52");
        grad.addColorStop(0.84, "#F8C87A");
        grad.addColorStop(1.0, "#DA9767");
        ctx.fillStyle = grad;
        ctx.fillRect(0, 0, 32, 512);
        const skyTex = new THREE.CanvasTexture(skyCanvas);
        skyTex.encoding = THREE.sRGBEncoding;

        scene.add(new THREE.Mesh(
            new THREE.SphereGeometry(245, 24, 24),
            new THREE.MeshBasicMaterial({ map: skyTex, side: THREE.BackSide, fog: false })
        ));

        // Drifting golden cloud dome
        cloudMesh = new THREE.Mesh(
            new THREE.SphereGeometry(225, 24, 16, 0, Math.PI * 2, 0, Math.PI * 0.52),
            new THREE.MeshBasicMaterial({ map: TEX.cloudLayer, transparent: true, opacity: 0.55, side: THREE.BackSide, depthWrite: false, fog: false })
        );
        scene.add(cloudMesh);

        // Glowing golden sunset disk
        const sunSprite = new THREE.Sprite(
            new THREE.SpriteMaterial({ map: TEX.sunGlow, transparent: true, fog: false, depthWrite: false, blending: THREE.AdditiveBlending })
        );
        sunSprite.scale.set(78, 78, 1);
        sunSprite.position.set(18, 25, -185);
        scene.add(sunSprite);

        // Soft diagonal volumetric-style god ray shafts
        const rayMat = new THREE.MeshBasicMaterial({
            color: 0xFFE3A1, transparent: true, opacity: 0.08,
            blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide, fog: false
        });
        for (let i = 0; i < 4; i++) {
            const ray = new THREE.Mesh(new THREE.PlaneGeometry(14 + i * 3, 140), rayMat);
            ray.position.set(-14 + i * 16, 36, -155 - i * 4);
            ray.rotation.z = -0.32 + i * 0.08;
            scene.add(ray);
        }

        // Faravahar emblem floating on far horizon
        const fara = new THREE.Sprite(
            new THREE.SpriteMaterial({ map: TEX.faravahar, transparent: true, fog: false, depthWrite: false, opacity: 0.85 })
        );
        fara.scale.set(108, 54, 1);
        fara.position.set(0, 38, -172);
        scene.add(fara);

        // Layered distant Zagros mountain range silhouettes
        const mMat1 = new THREE.MeshBasicMaterial({ color: 0x5A3D42, transparent: true, opacity: 0.72 });
        const mMat2 = new THREE.MeshBasicMaterial({ color: 0x7A4F44, transparent: true, opacity: 0.6 });
        for (let i = -6; i <= 6; i++) {
            const h1 = 22 + ((Math.abs(i) * 19 + 7) % 28);
            const cone1 = new THREE.Mesh(new THREE.ConeGeometry(28 + (i % 2) * 8, h1, 5), mMat1);
            cone1.position.set(i * 26, h1 * 0.5 - 3, -176 - (Math.abs(i) % 3) * 8);
            scene.add(cone1);

            const h2 = 14 + ((Math.abs(i) * 13 + 3) % 18);
            const cone2 = new THREE.Mesh(new THREE.ConeGeometry(20, h2, 4), mMat2);
            cone2.position.set(i * 24 + 10, h2 * 0.5 - 2, -148);
            scene.add(cone2);
        }

        // Rippled desert floor plane
        const desert = new THREE.Mesh(new THREE.PlaneGeometry(420, 360), matSand);
        desert.rotation.x = -Math.PI / 2;
        desert.position.set(0, -1.65, -110);
        scene.add(desert);
    }
    buildEnvironment();

    // =========================================================================
    //  Grand Apadana Track Segments, Gate of All Nations & Fluttering Banners
    // =========================================================================
    const trackSegments = [];

    function createSculptedColumn() {
        const g = new THREE.Group();
        const plinth = new THREE.Mesh(new THREE.BoxGeometry(1.68, 0.55, 1.68), matLimestone);
        plinth.position.y = 0.275;
        g.add(plinth);

        const bellBase = new THREE.Mesh(new THREE.CylinderGeometry(0.62, 0.8, 0.45, 18), matGlazed);
        bellBase.position.y = 0.78;
        g.add(bellBase);

        const torus = new THREE.Mesh(new THREE.TorusGeometry(0.58, 0.09, 10, 18), matGold);
        torus.rotation.x = Math.PI / 2;
        torus.position.y = 1.02;
        g.add(torus);

        const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.46, 0.54, 8.2, 20), matColumn);
        shaft.position.y = 5.15;
        shaft.castShadow = false;
        shaft.receiveShadow = false;
        g.add(shaft);

        const collar = new THREE.Mesh(new THREE.CylinderGeometry(0.6, 0.48, 0.55, 14), matGlazed);
        collar.position.y = 9.48;
        g.add(collar);

        // Double-bull / griffin sculpted capital silhouette
        const capCore = new THREE.Mesh(new THREE.BoxGeometry(1.65, 0.72, 0.96), matLimestone);
        capCore.position.y = 10.06;
        g.add(capCore);

        const headGeo = new THREE.CylinderGeometry(0.26, 0.22, 0.92, 10);
        const bullL = new THREE.Mesh(headGeo, matGold);
        bullL.rotation.z = Math.PI / 2;
        bullL.position.set(-0.92, 10.12, 0);
        g.add(bullL);
        const bullR = bullL.clone();
        bullR.position.x = 0.92;
        g.add(bullR);

        return g;
    }

    function createBannerMesh() {
        const geo = new THREE.PlaneGeometry(1.35, 3.3, 6, 12);
        const mesh = new THREE.Mesh(geo, matBanner);
        mesh.castShadow = false;
        const basePos = new Float32Array(geo.attributes.position.array);
        animatedBanners.push({ mesh, basePos, phase: Math.random() * Math.PI * 2 });
        return mesh;
    }

    function createWallFireAltar() {
        const g = new THREE.Group();
        const tier1 = new THREE.Mesh(new THREE.CylinderGeometry(0.42, 0.52, 0.28, 10), matBronze);
        tier1.position.y = 0.14;
        g.add(tier1);
        const stem = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.34, 0.92, 10), matBronze);
        stem.position.y = 0.72;
        g.add(stem);
        const bowl = new THREE.Mesh(new THREE.CylinderGeometry(0.58, 0.28, 0.36, 12), matGold);
        bowl.position.y = 1.3;
        g.add(bowl);

        const flameOuter = new THREE.Sprite(new THREE.SpriteMaterial({
            map: TEX.flame, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending
        }));
        flameOuter.scale.set(1.25, 1.65, 1);
        flameOuter.position.y = 1.98;
        g.add(flameOuter);

        fireFlickerItems.push({ sprite: flameOuter, baseScale: 1.25, phase: Math.random() * Math.PI * 2 });
        return g;
    }

    function createGateOfAllNations() {
        const g = new THREE.Group();
        const pierGeo = new THREE.BoxGeometry(2.3, 12.2, 2.6);
        const pierL = new THREE.Mesh(pierGeo, matWall);
        pierL.position.set(-TRACK_WIDTH / 2 - 1.65, 6.1, 0);
        pierL.castShadow = false;
        g.add(pierL);

        const pierR = pierL.clone();
        pierR.position.x = TRACK_WIDTH / 2 + 1.65;
        g.add(pierR);

        // Monumental glazed lintel beam spanning the entire road
        const lintel = new THREE.Mesh(new THREE.BoxGeometry(TRACK_WIDTH + 6.4, 2.5, 2.9), matGlazed);
        lintel.position.set(0, 12.1, 0);
        lintel.castShadow = false;
        g.add(lintel);

        const cornice = new THREE.Mesh(new THREE.BoxGeometry(TRACK_WIDTH + 7.2, 0.45, 3.25), matGold);
        cornice.position.set(0, 13.5, 0);
        g.add(cornice);

        // Stepped Achaemenid battlements (merlons) on top
        for (let x = -7; x <= 7; x += 2) {
            const m = new THREE.Mesh(new THREE.BoxGeometry(1.05, 0.85, 0.9), matLimestone);
            m.position.set(x, 14.1, 0);
            g.add(m);
        }

        // Flanking golden banners
        const bL = createBannerMesh();
        bL.position.set(-TRACK_WIDTH / 2 - 0.15, 8.6, 1.45);
        g.add(bL);

        const bR = createBannerMesh();
        bR.position.set(TRACK_WIDTH / 2 + 0.15, 8.6, 1.45);
        g.add(bR);

        return g;
    }

    function buildTrackSegment(zPos, withGate) {
        const seg = new THREE.Group();
        seg.position.z = zPos;

        const road = new THREE.Mesh(new THREE.PlaneGeometry(TRACK_WIDTH, SEGMENT_LEN), matRoad);
        road.rotation.x = -Math.PI / 2;
        road.receiveShadow = true;
        seg.add(road);

        // Low carved relief side walls
        const wallGeo = new THREE.BoxGeometry(1.2, 1.65, SEGMENT_LEN);
        const wallL = new THREE.Mesh(wallGeo, matWall);
        wallL.position.set(-TRACK_WIDTH / 2 - 0.6, 0.82, 0);
        wallL.receiveShadow = false;
        seg.add(wallL);

        const wallR = wallL.clone();
        wallR.position.x = TRACK_WIDTH / 2 + 0.6;
        seg.add(wallR);

        // Stepped gold coping strip
        const copeGeo = new THREE.BoxGeometry(1.36, 0.18, SEGMENT_LEN);
        const copeL = new THREE.Mesh(copeGeo, matGold);
        copeL.position.set(-TRACK_WIDTH / 2 - 0.6, 1.72, 0);
        seg.add(copeL);
        const copeR = copeL.clone();
        copeR.position.x = TRACK_WIDTH / 2 + 0.6;
        seg.add(copeR);

        // Multi-tiered colonnade + overhead architrave lintels
        [-6.5, 6.5].forEach((cz) => {
            const cL = createSculptedColumn();
            cL.position.set(-7.1, 0, cz);
            seg.add(cL);

            const cR = createSculptedColumn();
            cR.position.set(7.1, 0, cz);
            seg.add(cR);
        });

        const beamGeo = new THREE.BoxGeometry(1.6, 0.72, SEGMENT_LEN);
        const beamL = new THREE.Mesh(beamGeo, matWall);
        beamL.position.set(-7.1, 10.75, 0);
        seg.add(beamL);
        const beamR = beamL.clone();
        beamR.position.x = 7.1;
        seg.add(beamR);

        // Side fire altars
        const tL = createWallFireAltar();
        tL.position.set(-TRACK_WIDTH / 2 - 0.6, 1.8, 0);
        seg.add(tL);
        const tR = createWallFireAltar();
        tR.position.set(TRACK_WIDTH / 2 + 0.6, 1.8, 0);
        seg.add(tR);

        if (withGate) {
            seg.add(createGateOfAllNations());
        }

        scene.add(seg);
        return seg;
    }

    for (let i = 0; i < SEGMENT_COUNT; i++) {
        segmentIndexCounter++;
        trackSegments.push(buildTrackSegment(14 - i * SEGMENT_LEN, i % 4 === 2));
    }

    // =========================================================================
    //  Upgraded Immortal Guard (سرباز جاویدان) with Animated Cape & Shield Aura
    // =========================================================================
    function buildImmortalGuard() {
        const root = new THREE.Group();
        const bodyPivot = new THREE.Group();
        root.add(bodyPivot);

        // Pleated Persian tunic/robe
        const robe = new THREE.Mesh(new THREE.CylinderGeometry(0.32, 0.5, 1.2, 14), matLapis);
        robe.position.y = 1.08;
        robe.castShadow = true;
        bodyPivot.add(robe);

        // Layered lamellar armor chestplate
        const chest = new THREE.Mesh(new THREE.BoxGeometry(0.54, 0.58, 0.42), matBronze);
        chest.position.set(0, 1.4, 0.04);
        chest.castShadow = true;
        bodyPivot.add(chest);

        const chestTrim = new THREE.Mesh(new THREE.BoxGeometry(0.46, 0.42, 0.45), matTurquoise);
        chestTrim.position.set(0, 1.42, 0.05);
        bodyPivot.add(chestTrim);

        // Gold royal belt & buckle
        const belt = new THREE.Mesh(new THREE.CylinderGeometry(0.39, 0.42, 0.17, 14), matGold);
        belt.position.y = 1.04;
        bodyPivot.add(belt);

        // Animated trailing crimson-gold cape
        const capeGeo = new THREE.PlaneGeometry(0.68, 1.12, 4, 8);
        const capeMat = new THREE.MeshStandardMaterial({ color: 0x8F2326, roughness: 0.78, side: THREE.DoubleSide });
        const cape = new THREE.Mesh(capeGeo, capeMat);
        cape.position.set(0, 1.18, 0.34);
        cape.rotation.x = 0.35;
        cape.castShadow = true;
        const capeBase = new Float32Array(capeGeo.attributes.position.array);
        bodyPivot.add(cape);

        // Head, beard & crested Persian tiara
        const headGroup = new THREE.Group();
        headGroup.position.set(0, 1.94, 0);
        bodyPivot.add(headGroup);

        const skinMat = new THREE.MeshStandardMaterial({ color: 0xCB9268, roughness: 0.68 });
        const head = new THREE.Mesh(new THREE.SphereGeometry(0.24, 16, 16), skinMat);
        head.castShadow = true;
        headGroup.add(head);

        const beard = new THREE.Mesh(
            new THREE.BoxGeometry(0.27, 0.24, 0.18),
            new THREE.MeshStandardMaterial({ color: 0x1E1611, roughness: 0.86 })
        );
        beard.position.set(0, -0.16, -0.13);
        headGroup.add(beard);

        const tiara = new THREE.Mesh(new THREE.CylinderGeometry(0.27, 0.24, 0.38, 16), matGold);
        tiara.position.y = 0.26;
        tiara.castShadow = true;
        headGroup.add(tiara);

        const crest = new THREE.Mesh(new THREE.ConeGeometry(0.08, 0.28, 8), matTurquoise);
        crest.position.set(0, 0.56, 0.04);
        crest.rotation.x = 0.25;
        headGroup.add(crest);

        // Left arm + embossed Achaemenid shield
        const armL = new THREE.Group();
        armL.position.set(-0.44, 1.56, 0);
        bodyPivot.add(armL);
        const armLMesh = new THREE.Mesh(new THREE.CylinderGeometry(0.1, 0.09, 0.7, 10), matLapis);
        armLMesh.position.y = -0.32;
        armLMesh.castShadow = true;
        armL.add(armLMesh);

        const shieldDisc = new THREE.Mesh(new THREE.CylinderGeometry(0.35, 0.35, 0.07, 16), matGlazed);
        shieldDisc.rotation.z = Math.PI / 2;
        shieldDisc.position.set(-0.14, -0.45, 0.06);
        shieldDisc.castShadow = true;
        armL.add(shieldDisc);
        const shieldRim = new THREE.Mesh(new THREE.TorusGeometry(0.35, 0.036, 8, 20), matGold);
        shieldRim.rotation.y = Math.PI / 2;
        shieldRim.position.set(-0.17, -0.45, 0.06);
        armL.add(shieldRim);

        // Right arm + golden-pomegranate Immortal spear
        const armR = new THREE.Group();
        armR.position.set(0.44, 1.56, 0);
        bodyPivot.add(armR);
        const armRMesh = new THREE.Mesh(new THREE.CylinderGeometry(0.1, 0.09, 0.7, 10), matLapis);
        armRMesh.position.y = -0.32;
        armRMesh.castShadow = true;
        armR.add(armRMesh);

        const spearShaft = new THREE.Mesh(new THREE.CylinderGeometry(0.034, 0.034, 2.45, 8), matBronze);
        spearShaft.rotation.x = Math.PI / 2.25;
        spearShaft.position.set(0.1, -0.46, -0.22);
        spearShaft.castShadow = true;
        armR.add(spearShaft);

        const spearTip = new THREE.Mesh(new THREE.ConeGeometry(0.085, 0.32, 6), matGold);
        spearTip.rotation.x = -Math.PI / 2.25;
        spearTip.position.set(0.1, -0.2, -1.42);
        armR.add(spearTip);

        const spearPom = new THREE.Mesh(new THREE.SphereGeometry(0.08, 10, 10), matGold);
        spearPom.position.set(0.1, -0.74, 0.98);
        armR.add(spearPom);

        // Legs
        const legL = new THREE.Group();
        legL.position.set(-0.19, 0.72, 0);
        bodyPivot.add(legL);
        const legLMesh = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.09, 0.72, 10), matTerracotta);
        legLMesh.position.y = -0.36;
        legLMesh.castShadow = true;
        legL.add(legLMesh);

        const legR = new THREE.Group();
        legR.position.set(0.19, 0.72, 0);
        bodyPivot.add(legR);
        const legRMesh = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.09, 0.72, 10), matTerracotta);
        legRMesh.position.y = -0.36;
        legRMesh.castShadow = true;
        legR.add(legRMesh);

        // Glowing Shield Power-Up Aura Dome
        const shieldAura = new THREE.Mesh(
            new THREE.SphereGeometry(1.42, 20, 20),
            new THREE.MeshBasicMaterial({
                color: 0x4FD1C5, transparent: true, opacity: 0.24,
                blending: THREE.AdditiveBlending, depthWrite: false, wireframe: false
            })
        );
        shieldAura.position.y = 1.15;
        shieldAura.visible = false;
        root.add(shieldAura);

        // Ground contact shadow disc
        const shadowDisc = new THREE.Mesh(
            new THREE.CircleGeometry(0.68, 20),
            new THREE.MeshBasicMaterial({ color: 0x160D06, transparent: true, opacity: 0.38, depthWrite: false })
        );
        shadowDisc.rotation.x = -Math.PI / 2;
        shadowDisc.position.y = 0.03;
        scene.add(shadowDisc);

        scene.add(root);
        return { root, bodyPivot, cape, capeBase, armL, armR, legL, legR, shieldAura, shadowDisc };
    }

    const player = buildImmortalGuard();

    // =========================================================================
    //  Obstacles, Embossed Daric Coins & Glowing Power-Up Relics
    // =========================================================================
    function createObstacle(type, laneIdx) {
        const g = new THREE.Group();
        g.position.set(LANES[laneIdx], 0, -162);

        const data = {
            mesh: g, type, lane: laneIdx,
            hitHalfW: 0.72, hitMinY: 0, hitMaxY: 2.2, hitHalfZ: 0.55,
            isFire: false, flameSprite: null
        };

        if (type === "column") {
            const base = new THREE.Mesh(new THREE.BoxGeometry(1.56, 0.56, 1.56), matLimestone);
            base.position.y = 0.28;
            base.castShadow = true;
            g.add(base);

            const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.54, 0.62, 4.6, 18), matColumn);
            shaft.position.y = 2.86;
            shaft.castShadow = true;
            shaft.receiveShadow = true;
            g.add(shaft);

            const cap = new THREE.Mesh(new THREE.BoxGeometry(1.7, 0.62, 1.15), matGold);
            cap.position.y = 5.3;
            cap.castShadow = true;
            g.add(cap);

            // Rubble chips around column base
            for (let k = 0; k < 3; k++) {
                const chip = new THREE.Mesh(new THREE.DodecahedronGeometry(0.18 + k * 0.04, 0), matLimestone);
                chip.position.set((k - 1) * 0.72, 0.14, 0.65 - k * 0.25);
                g.add(chip);
            }

            data.hitHalfW = 0.76;
            data.hitMaxY = 5.5;
            data.hitHalfZ = 0.68;
        } else if (type === "firebowl") {
            // Triple-tiered bronze fire altar (آتشدان)
            const t1 = new THREE.Mesh(new THREE.BoxGeometry(1.28, 0.22, 1.28), matLimestone);
            t1.position.y = 0.11;
            g.add(t1);
            const t2 = new THREE.Mesh(new THREE.CylinderGeometry(0.38, 0.54, 0.48, 12), matBronze);
            t2.position.y = 0.46;
            t2.castShadow = true;
            g.add(t2);
            const bowl = new THREE.Mesh(new THREE.CylinderGeometry(0.78, 0.4, 0.36, 14), matGold);
            bowl.position.y = 0.84;
            bowl.castShadow = true;
            g.add(bowl);

            const coals = new THREE.Mesh(
                new THREE.CylinderGeometry(0.64, 0.58, 0.12, 12),
                new THREE.MeshBasicMaterial({ color: 0xFF4500 })
            );
            coals.position.y = 1.0;
            g.add(coals);

            const flame = new THREE.Sprite(new THREE.SpriteMaterial({
                map: TEX.flame, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending
            }));
            flame.scale.set(1.65, 1.9, 1);
            flame.position.y = 1.62;
            g.add(flame);

            data.hitHalfW = 0.7;
            data.hitMaxY = 1.08;
            data.hitHalfZ = 0.6;
            data.isFire = true;
            data.flameSprite = flame;
        } else if (type === "shield") {
            const stand = new THREE.Mesh(new THREE.BoxGeometry(1.6, 0.24, 0.56), matBronze);
            stand.position.y = 0.12;
            g.add(stand);

            const board = new THREE.Mesh(new THREE.BoxGeometry(1.56, 0.98, 0.24), matGlazed);
            board.position.y = 0.64;
            board.castShadow = true;
            g.add(board);

            const rim = new THREE.Mesh(new THREE.BoxGeometry(1.68, 0.14, 0.3), matGold);
            rim.position.y = 1.08;
            g.add(rim);

            const boss = new THREE.Mesh(new THREE.CylinderGeometry(0.26, 0.3, 0.14, 14), matGold);
            boss.rotation.x = Math.PI / 2;
            boss.position.set(0, 0.64, 0.14);
            g.add(boss);

            data.hitHalfW = 0.78;
            data.hitMaxY = 1.1;
            data.hitHalfZ = 0.36;
        } else if (type === "arch") {
            const postGeo = new THREE.BoxGeometry(0.36, 3.5, 0.62);
            const pL = new THREE.Mesh(postGeo, matWall);
            pL.position.set(-1.05, 1.75, 0);
            pL.castShadow = true;
            g.add(pL);
            const pR = pL.clone();
            pR.position.x = 1.05;
            g.add(pR);

            const beam = new THREE.Mesh(new THREE.BoxGeometry(2.48, 1.65, 0.76), matGlazed);
            beam.position.set(0, 2.32, 0);
            beam.castShadow = true;
            g.add(beam);

            const trim = new THREE.Mesh(new THREE.BoxGeometry(2.56, 0.18, 0.84), matGold);
            trim.position.set(0, 1.48, 0);
            g.add(trim);

            data.hitHalfW = 0.9;
            data.hitMinY = 1.25;
            data.hitMaxY = 3.35;
            data.hitHalfZ = 0.48;
        }

        scene.add(g);
        activeObstacles.push(data);
    }

    function createCoin(laneIdx, zPos, yPos) {
        const g = new THREE.Group();
        g.position.set(LANES[laneIdx], yPos, zPos);

        const disc = new THREE.Mesh(new THREE.CylinderGeometry(0.4, 0.4, 0.1, 18), [matGold, matCoinFace, matCoinFace]);
        disc.rotation.x = Math.PI / 2;
        g.add(disc);

        const glow = new THREE.Sprite(new THREE.SpriteMaterial({
            map: TEX.coinGlow, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending
        }));
        glow.scale.set(1.4, 1.4, 1);
        g.add(glow);

        scene.add(g);
        activeCoins.push({ mesh: g, lane: laneIdx, collected: false, phase: Math.random() * Math.PI * 2 });
    }

    function createPowerup(type, laneIdx, zPos) {
        const g = new THREE.Group();
        g.position.set(LANES[laneIdx], 1.35, zPos);

        const color = type === "magnet" ? 0xD4AF37 : type === "shield" ? 0x4FD1C5 : 0xFF9F43;
        const core = new THREE.Mesh(
            new THREE.OctahedronGeometry(0.46, 0),
            new THREE.MeshStandardMaterial({ color, roughness: 0.2, metalness: 0.85, emissive: color, emissiveIntensity: 0.45 })
        );
        g.add(core);

        const ring = new THREE.Mesh(
            new THREE.TorusGeometry(0.62, 0.045, 8, 24),
            new THREE.MeshBasicMaterial({ color: 0xFFF3C4, transparent: true, opacity: 0.9 })
        );
        g.add(ring);

        const halo = new THREE.Sprite(new THREE.SpriteMaterial({
            map: TEX.coinGlow, color, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending
        }));
        halo.scale.set(2.1, 2.1, 1);
        g.add(halo);

        scene.add(g);
        activePowerups.push({ mesh: g, core, ring, type, lane: laneIdx, phase: Math.random() * Math.PI * 2 });
    }

    // =========================================================================
    //  Particles: Dust, Golden Sparks/Bursts & Ambient Embers
    // =========================================================================
    const dustGeo = new THREE.SphereGeometry(0.14, 6, 6);
    function spawnDust(count = 1) {
        for (let i = 0; i < count; i++) {
            const m = new THREE.Mesh(dustGeo, new THREE.MeshBasicMaterial({ color: 0xE6C89A, transparent: true, opacity: 0.6 }));
            m.position.set(playerX + (Math.random() - 0.5) * 0.55, 0.14, 0.3 + Math.random() * 0.35);
            const s = 0.6 + Math.random() * 0.75;
            m.scale.set(s, s, s);
            scene.add(m);
            dustParticles.push({ mesh: m, life: 0.42, maxLife: 0.42, vy: 0.65 + Math.random() * 0.7, vx: (Math.random() - 0.5) * 0.9 });
        }
    }

    function spawnBurst(pos, colorHex = 0xFFE57F, count = 12) {
        for (let i = 0; i < count; i++) {
            const m = new THREE.Mesh(
                new THREE.OctahedronGeometry(0.11, 0),
                new THREE.MeshBasicMaterial({ color: colorHex, transparent: true, opacity: 1 })
            );
            m.position.copy(pos);
            const ang = (i / count) * Math.PI * 2;
            const spd = 2.8 + Math.random() * 2.8;
            scene.add(m);
            particleBursts.push({
                mesh: m, vx: Math.cos(ang) * spd, vy: 2.2 + Math.random() * 2.8, vz: Math.sin(ang) * spd,
                life: 0.46, maxLife: 0.46
            });
        }
    }

    const maxEmbers = 110;
    const emberPositions = new Float32Array(maxEmbers * 3);
    for (let i = 0; i < maxEmbers; i++) {
        emberPositions[i * 3] = (Math.random() - 0.5) * 16;
        emberPositions[i * 3 + 1] = 0.6 + Math.random() * 9;
        emberPositions[i * 3 + 2] = -Math.random() * 110;
    }
    const emberGeo = new THREE.BufferGeometry();
    emberGeo.setAttribute("position", new THREE.BufferAttribute(emberPositions, 3));
    const emberPoints = new THREE.Points(emberGeo, new THREE.PointsMaterial({
        color: 0xFFB84D, size: 0.25, transparent: true, opacity: 0.85,
        blending: THREE.AdditiveBlending, depthWrite: false
    }));
    scene.add(emberPoints);

    // =========================================================================
    //  Guaranteed-Fair Wave Generator
    // =========================================================================
    function spawnWave() {
        const lanes = [0, 1, 2];
        const safeLane = lanes[Math.floor(Math.random() * 3)];
        const difficulty = Math.min(1, distance / 1800);
        const obstacleCount = Math.random() < (0.4 + difficulty * 0.36) ? 2 : 1;

        const candidates = lanes.filter((l) => l !== safeLane);
        const chosen = obstacleCount === 1
            ? [candidates[Math.floor(Math.random() * candidates.length)]]
            : candidates;

        const types = ["column", "firebowl", "shield", "arch"];
        chosen.forEach((laneIdx) => {
            const type = types[Math.floor(Math.random() * types.length)];
            createObstacle(type, laneIdx);
            if ((type === "firebowl" || type === "shield") && Math.random() < 0.55) {
                createCoin(laneIdx, -162, 2.45);
            }
        });

        // Coin ribbon OR glowing power-up relic along the safe lane
        if (Math.random() < 0.14) {
            const puTypes = ["magnet", "shield", "double"];
            createPowerup(puTypes[Math.floor(Math.random() * puTypes.length)], safeLane, -162);
        } else if (Math.random() < 0.86) {
            const count = 3 + Math.floor(Math.random() * 4);
            for (let i = 0; i < count; i++) {
                createCoin(safeLane, -162 - i * 2.7, 1.05);
            }
        }
    }

    // =========================================================================
    //  Quality Settings & Resize
    // =========================================================================
    function applyQuality(presetName) {
        if (!QUALITY_PRESETS[presetName]) return;
        currentQuality = presetName;
        saveQuality(presetName);
        const cfg = QUALITY_PRESETS[presetName];

        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, cfg.maxDpr));
        renderer.setSize(window.innerWidth, window.innerHeight, false);
        renderer.shadowMap.enabled = cfg.shadows;
        sunLight.castShadow = cfg.shadows;

        if (sunLight.shadow.mapSize.width !== cfg.shadowSize) {
            sunLight.shadow.mapSize.width = cfg.shadowSize;
            sunLight.shadow.mapSize.height = cfg.shadowSize;
            if (sunLight.shadow.map) {
                sunLight.shadow.map.dispose();
                sunLight.shadow.map = null;
            }
        }

        scene.fog.density = cfg.fogDensity;
        qualityBtns.forEach((btn) => btn.classList.toggle("active", btn.dataset.quality === presetName));
    }

    function resize() {
        const w = window.innerWidth;
        const h = window.innerHeight;
        camera.aspect = w / h;
        camera.updateProjectionMatrix();
        const cfg = QUALITY_PRESETS[currentQuality];
        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, cfg.maxDpr));
        renderer.setSize(w, h, false);
        speedCanvas.width = w;
        speedCanvas.height = h;
    }
    window.addEventListener("resize", resize);

    // =========================================================================
    //  Controls (Touch Swipe + Keyboard)
    // =========================================================================
    function moveLeft() {
        if (state !== "playing" || stumbleActive) return;
        if (targetLane > 0) {
            targetLane--;
            laneBank = -0.44;
            playSfx("lane", 0.55);
        }
    }

    function moveRight() {
        if (state !== "playing" || stumbleActive) return;
        if (targetLane < 2) {
            targetLane++;
            laneBank = 0.44;
            playSfx("lane", 0.55);
        }
    }

    function doJump() {
        if (state !== "playing" || stumbleActive) return;
        if (!isJumping) {
            isJumping = true;
            isSliding = false;
            slideTimer = 0;
            playerVelY = 15.4;
            squashY = 1.22;
            playSfx("jump", 0.6);
        }
    }

    function doSlide() {
        if (state !== "playing" || stumbleActive) return;
        if (isJumping) playerVelY = -26;
        isSliding = true;
        slideTimer = 0.48;
        squashY = 0.64;
        playSfx("slide", 0.62);
    }

    let touchStartX = 0, touchStartY = 0, touchHandled = false;
    canvas.addEventListener("touchstart", (e) => {
        if (!e.touches.length) return;
        touchStartX = e.touches[0].clientX;
        touchStartY = e.touches[0].clientY;
        touchHandled = false;
    }, { passive: true });

    canvas.addEventListener("touchmove", (e) => {
        if (touchHandled || state !== "playing" || !e.touches.length) return;
        const dx = e.touches[0].clientX - touchStartX;
        const dy = e.touches[0].clientY - touchStartY;
        if (Math.abs(dx) > 26 || Math.abs(dy) > 26) {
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
    //  State Transitions & HUD Updates
    // =========================================================================
    function clearEntities() {
        activeObstacles.forEach((o) => scene.remove(o.mesh));
        activeObstacles = [];
        activeCoins.forEach((c) => scene.remove(c.mesh));
        activeCoins = [];
        activePowerups.forEach((p) => scene.remove(p.mesh));
        activePowerups = [];
        particleBursts.forEach((p) => scene.remove(p.mesh));
        particleBursts = [];
        dustParticles.forEach((d) => scene.remove(d.mesh));
        dustParticles = [];
    }

    function updateStartBanner() {
        bestScore = loadBestScore();
        totalCoins = loadTotalCoins();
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
        } else {
            comboPillEl.classList.add("hidden");
        }

        puMagnetEl.classList.toggle("hidden", magnetTimer <= 0);
        if (magnetTimer > 0) puMagnetFill.style.width = `${(magnetTimer / POWERUP_DURATIONS.magnet) * 100}%`;

        puShieldEl.classList.toggle("hidden", shieldTimer <= 0);
        if (shieldTimer > 0) puShieldFill.style.width = `${(shieldTimer / POWERUP_DURATIONS.shield) * 100}%`;

        puDoubleEl.classList.toggle("hidden", doubleTimer <= 0);
        if (doubleTimer > 0) puDoubleFill.style.width = `${(doubleTimer / POWERUP_DURATIONS.double) * 100}%`;
    }

    function resetRunState() {
        clearEntities();
        score = 0; distance = 0; runCoins = 0; speed = 31;
        shakePower = 0; slowMoTimer = 0; stumbleActive = false; crashTimer = 0;
        comboCount = 0; comboTimer = 0;
        magnetTimer = 0; shieldTimer = 0; doubleTimer = 0;
        spawnDistAccum = 0; nextWaveSpacing = 28;

        targetLane = 1; playerX = 0; playerY = 0; playerVelY = 0;
        isJumping = false; isSliding = false; slideTimer = 0;
        laneBank = 0; squashY = 1; cameraDip = 0; footstepTimer = 0;

        player.root.position.set(0, 0, 0);
        player.root.rotation.set(0, 0, 0);
        player.bodyPivot.position.set(0, 0, 0);
        player.bodyPivot.rotation.set(0, 0, 0);
        player.bodyPivot.scale.set(1, 1, 1);
        player.shieldAura.visible = false;
        updateHud();
    }

    function startGame() {
        resetRunState();
        state = "playing";
        startScreen.classList.add("hidden");
        pauseScreen.classList.add("hidden");
        gameOverScreen.classList.add("hidden");
        hudEl.classList.remove("hidden");
        startBgMusic();
        lastFrameTime = performance.now();
    }

    function pauseGame() {
        if (state !== "playing") return;
        state = "paused";
        bgMusic.pause();
        pauseScreen.classList.remove("hidden");
    }

    function resumeGame() {
        if (state !== "paused") return;
        state = "playing";
        pauseScreen.classList.add("hidden");
        startBgMusic();
        lastFrameTime = performance.now();
    }

    function goHome() {
        resetRunState();
        bgMusic.pause();
        state = "menu";
        hudEl.classList.add("hidden");
        pauseScreen.classList.add("hidden");
        gameOverScreen.classList.add("hidden");
        startScreen.classList.remove("hidden");
        updateStartBanner();
    }

    function finishGameOver() {
        state = "gameover";
        bgMusic.pause();
        hudEl.classList.add("hidden");
        const finalScore = Math.floor(score);
        const isNew = finalScore > bestScore;
        if (isNew) {
            bestScore = finalScore;
            saveBestScore(bestScore);
        }
        addTotalCoins(runCoins);

        goScoreEl.textContent = toFa(finalScore);
        goBestEl.textContent = toFa(bestScore);
        goCoinsEl.textContent = toFa(runCoins);
        goBadgeEl.classList.toggle("hidden", !isNew);
        gameOverScreen.classList.remove("hidden");
    }

    btnStart.addEventListener("click", startGame);
    btnPause.addEventListener("click", pauseGame);
    btnResume.addEventListener("click", resumeGame);
    btnPauseHome.addEventListener("click", goHome);
    btnRestart.addEventListener("click", startGame);
    btnHome.addEventListener("click", goHome);

    btnFpsToggle.addEventListener("click", () => {
        debugMode = (debugMode + 1) % 3;
        if (debugMode === 0) fpsBadgeEl.textContent = "FPS";
    });

    qualityBtns.forEach((btn) => btn.addEventListener("click", () => applyQuality(btn.dataset.quality)));

    // Android lifecycle hooks
    window.onAndroidPause = () => {
        if (state === "playing") pauseGame();
        bgMusic.pause();
    };
    window.onAndroidResume = () => {
        lastFrameTime = performance.now();
        if (state === "playing" && !isMuted) bgMusic.play().catch(() => {});
    };
    window.onAndroidBack = () => {
        if (state === "playing") { pauseGame(); return true; }
        if (state === "paused") { resumeGame(); return true; }
        if (state === "gameover") { goHome(); return true; }
        return false;
    };

    // =========================================================================
    //  Dynamic Speed Lines Overlay
    // =========================================================================
    function drawSpeedLines(intensity) {
        const w = speedCanvas.width, h = speedCanvas.height;
        speedCtx.clearRect(0, 0, w, h);
        if (intensity <= 0.05 || state !== "playing") return;
        speedCtx.save();
        speedCtx.strokeStyle = `rgba(255, 232, 165, ${Math.min(0.32, intensity * 0.32)})`;
        speedCtx.lineWidth = 1.6;
        const count = Math.floor(8 + intensity * 16);
        for (let i = 0; i < count; i++) {
            const side = i % 2 === 0 ? 0 : w;
            const y = ((i * 71 + timeElapsed * 440) % h);
            const len = 36 + intensity * 72;
            speedCtx.beginPath();
            speedCtx.moveTo(side, y);
            speedCtx.lineTo(side === 0 ? len : w - len, y + 6);
            speedCtx.stroke();
        }
        speedCtx.restore();
    }

    // =========================================================================
    //  Main Animation Loop
    // =========================================================================
    let lastFrameTime = performance.now();
    let frameCount = 0;

    function animate(now) {
        requestAnimationFrame(animate);
        frameCount++;
        let rawDt = Math.min(0.04, Math.max(0.001, (now - lastFrameTime) / 1000));
        lastFrameTime = now;

        // Impact slow-motion scaling
        let dt = rawDt;
        if (slowMoTimer > 0) {
            slowMoTimer -= rawDt;
            dt = rawDt * 0.36;
        }

        // FPS / Draw-call readout
        fpsFrames++;
        fpsAccum += rawDt;
        if (fpsAccum >= 0.4) {
            fpsValue = Math.round(fpsFrames / fpsAccum);
            fpsFrames = 0;
            fpsAccum = 0;
            if (debugMode === 1) fpsBadgeEl.textContent = `${fpsValue} FPS`;
            else if (debugMode === 2) fpsBadgeEl.textContent = `${fpsValue}F | ${renderer.info.render.calls}DC`;
        }

        const cfg = QUALITY_PRESETS[currentQuality];
        if (state !== "paused") timeElapsed += dt;

        // Drift sunset cloud dome
        if (cloudMesh && state !== "paused") cloudMesh.rotation.y += dt * 0.008;

        // Flutter hanging banners (throttled every 2nd frame & frustum distance culled)
        if (state !== "paused" && (frameCount & 1) === 0) {
            for (let b = 0; b < animatedBanners.length; b++) {
                const bn = animatedBanners[b];
                const wpZ = bn.mesh.parent && bn.mesh.parent.parent ? bn.mesh.parent.parent.position.z : 0;
                if (wpZ < -125 || wpZ > 22) continue;
                const pos = bn.mesh.geometry.attributes.position;
                const arr = pos.array;
                const base = bn.basePos;
                for (let i = 0; i < arr.length; i += 3) {
                    const y = base[i + 1];
                    const weight = Math.max(0, (1.65 - y) / 3.3);
                    arr[i + 2] = base[i + 2] + Math.sin(timeElapsed * 3.8 + y * 1.9 + bn.phase) * 0.22 * weight;
                }
                pos.needsUpdate = true;
            }
        }

        // Animate Immortal Guard cape wave (throttled every 2nd frame)
        if ((frameCount & 1) === 0) {
            const pos = player.cape.geometry.attributes.position;
            const arr = pos.array;
            const base = player.capeBase;
            const waveSpeed = state === "playing" ? (6 + speed * 0.22) : 2.6;
            for (let i = 0; i < arr.length; i += 3) {
                const y = base[i + 1];
                const w = Math.max(0, (0.56 - y) / 1.12);
                arr[i + 2] = base[i + 2] + Math.sin(timeElapsed * waveSpeed + y * 4.5) * 0.16 * w;
            }
            pos.needsUpdate = true;
        }

        // Flicker fire altars
        fireFlickerItems.forEach((f) => {
            const fl = 0.88 + Math.sin(timeElapsed * 16 + f.phase) * 0.12 + Math.cos(timeElapsed * 25 + f.phase) * 0.06;
            f.sprite.scale.set(f.baseScale * fl, f.baseScale * 1.32 * fl, 1);
        });

        // Floating golden embers / dust motes
        const ePos = emberGeo.attributes.position.array;
        for (let i = 0; i < Math.min(maxEmbers, cfg.embers); i++) {
            ePos[i * 3 + 1] += dt * (1.1 + (i % 5) * 0.3);
            ePos[i * 3] += Math.sin(timeElapsed * 1.7 + i) * dt * 0.45;
            if (state === "playing") ePos[i * 3 + 2] += dt * speed * 0.55;
            if (ePos[i * 3 + 1] > 10) ePos[i * 3 + 1] = 0.5;
            if (ePos[i * 3 + 2] > 14) ePos[i * 3 + 2] = -110;
        }
        emberGeo.attributes.position.needsUpdate = true;

        if (state === "loading" || state === "menu") {
            camera.position.x = Math.sin(timeElapsed * 0.28) * 1.45;
            camera.position.y = 4.65 + Math.sin(timeElapsed * 0.48) * 0.22;
            camera.position.z = 9.4;
            camera.lookAt(0, 2.2, -20);
            player.bodyPivot.position.y = Math.sin(timeElapsed * 2.1) * 0.04;
            renderer.render(scene, camera);
            return;
        }

        if (state === "playing") {
            const activeSpeed = stumbleActive ? speed * 0.16 : speed;

            // Infinite scrolling track segments
            for (let i = 0; i < trackSegments.length; i++) {
                trackSegments[i].position.z += activeSpeed * dt;
                if (trackSegments[i].position.z > 30) {
                    trackSegments[i].position.z -= SEGMENT_LEN * SEGMENT_COUNT;
                }
            }

            if (!stumbleActive) {
                // Power-up & combo countdowns
                if (magnetTimer > 0) magnetTimer = Math.max(0, magnetTimer - rawDt);
                if (shieldTimer > 0) shieldTimer = Math.max(0, shieldTimer - rawDt);
                if (doubleTimer > 0) doubleTimer = Math.max(0, doubleTimer - rawDt);
                if (comboTimer > 0) {
                    comboTimer -= rawDt;
                    if (comboTimer <= 0) comboCount = 0;
                }
                player.shieldAura.visible = shieldTimer > 0;
                if (shieldTimer > 0) {
                    player.shieldAura.rotation.y += rawDt * 1.6;
                    player.shieldAura.material.opacity = shieldTimer < 2.5 ? (0.14 + Math.abs(Math.sin(timeElapsed * 10)) * 0.2) : 0.24;
                }

                const scoreMult = (doubleTimer > 0 ? 2 : 1) * (comboCount >= 4 ? Math.min(4, 1 + Math.floor(comboCount / 4) * 0.5) : 1);
                speed = Math.min(64, speed + dt * 0.58);
                distance += activeSpeed * dt;
                score += activeSpeed * dt * 0.78 * scoreMult;

                // Snappier lane interpolation & bank
                playerX += (LANES[targetLane] - playerX) * Math.min(1, dt * 20);
                laneBank += (0 - laneBank) * Math.min(1, dt * 10.5);

                // Tight high-speed jump physics + landing dip
                if (isJumping) {
                    playerY += playerVelY * dt;
                    playerVelY -= 45.0 * dt;
                    if (playerY <= 0) {
                        playerY = 0; playerVelY = 0; isJumping = false;
                        squashY = 0.78; cameraDip = -0.35;
                        spawnDust(4);
                        playSfx("footstep", 0.55);
                    }
                }
                cameraDip += (0 - cameraDip) * Math.min(1, dt * 10);

                if (isSliding) {
                    slideTimer -= dt;
                    if (slideTimer <= 0) isSliding = false;
                }
                squashY += (1 - squashY) * Math.min(1, dt * 12);

                // Energetic running stride matched to faster ground speed
                const stride = timeElapsed * (13.5 + speed * 0.28);
                if (isSliding) {
                    player.bodyPivot.rotation.x = 1.08;
                    player.bodyPivot.position.y = -0.46;
                    player.legL.rotation.x = -0.35;
                    player.legR.rotation.x = 0.28;
                } else if (isJumping) {
                    player.bodyPivot.rotation.x = -0.2;
                    player.bodyPivot.position.y = 0;
                    player.legL.rotation.x = 0.6;
                    player.legR.rotation.x = -0.48;
                    player.armL.rotation.x = -0.5;
                    player.armR.rotation.x = 0.35;
                } else {
                    player.bodyPivot.rotation.x = 0.1;
                    player.bodyPivot.position.y = Math.abs(Math.sin(stride)) * 0.15;
                    player.legL.rotation.x = Math.sin(stride) * 0.94;
                    player.legR.rotation.x = -Math.sin(stride) * 0.94;
                    player.armL.rotation.x = -Math.sin(stride) * 0.68;
                    player.armR.rotation.x = Math.sin(stride) * 0.48;

                    footstepTimer -= dt;
                    if (footstepTimer <= 0) {
                        footstepTimer = Math.max(0.16, 0.30 - speed * 0.003);
                        playSfx("footstep", 0.2);
                    }
                }

                player.bodyPivot.scale.set(1 / Math.sqrt(squashY), squashY, 1 / Math.sqrt(squashY));
                player.root.position.set(playerX, playerY, 0);
                player.root.rotation.z = -laneBank;
                player.shadowDisc.position.set(playerX, 0.03, 0);
                const ss = Math.max(0.4, 1 - playerY * 0.18);
                player.shadowDisc.scale.set(ss, ss, 1);

                // Foot dust
                if (!isJumping) {
                    dustSpawnTimer -= dt;
                    if (dustSpawnTimer <= 0) {
                        dustSpawnTimer = cfg.dustRate;
                        spawnDust(1);
                    }
                }

                // Wave spawn
                spawnDistAccum += activeSpeed * dt;
                if (spawnDistAccum >= nextWaveSpacing) {
                    spawnDistAccum = 0;
                    nextWaveSpacing = Math.max(21.0, 29.0 - speed * 0.14 + (Math.random() - 0.5) * 4.0);
                    spawnWave();
                }

                updateHud();
            } else {
                crashTimer -= rawDt;
                player.bodyPivot.rotation.x = Math.min(1.45, player.bodyPivot.rotation.x + dt * 6);
                if (crashTimer <= 0) finishGameOver();
            }

            // Obstacles & collision
            const pHalfW = 0.36;
            const pMinY = playerY;
            const pMaxY = playerY + (isSliding ? 0.92 : 2.02);
            let flIdx = 0;
            for (let i = 0; i < fireLights.length; i++) fireLights[i].intensity = 0;

            for (let i = activeObstacles.length - 1; i >= 0; i--) {
                const o = activeObstacles[i];
                o.mesh.position.z += activeSpeed * dt;
                if (o.isFire && o.flameSprite) {
                    const fl = 0.9 + Math.sin(timeElapsed * 18 + i) * 0.14;
                    o.flameSprite.scale.set(1.65 * fl, 1.9 * fl, 1);
                    if (flIdx < cfg.pointLights && o.mesh.position.z > -46 && o.mesh.position.z < 6) {
                        const pl = fireLights[flIdx++];
                        pl.position.set(o.mesh.position.x, 2.0, o.mesh.position.z);
                        pl.intensity = 3.0 + Math.sin(timeElapsed * 24 + i) * 0.6;
                    }
                }

                if (!stumbleActive && Math.abs(o.mesh.position.z) < (o.hitHalfZ + 0.36)) {
                    const ox = Math.abs(playerX - o.mesh.position.x) < (o.hitHalfW + pHalfW);
                    const oy = pMaxY > o.hitMinY && pMinY < o.hitMaxY;
                    if (ox && oy) {
                        if (shieldTimer > 0) {
                            // Shield absorbs hit!
                            shieldTimer = 0;
                            player.shieldAura.visible = false;
                            shakePower = 0.55;
                            slowMoTimer = 0.22;
                            spawnBurst(o.mesh.position, 0x4FD1C5, 18);
                            playSfx("powerup", 0.75, 0.72);
                            scene.remove(o.mesh);
                            activeObstacles.splice(i, 1);
                            continue;
                        } else {
                            stumbleActive = true;
                            crashTimer = 0.65;
                            slowMoTimer = 0.3;
                            shakePower = 0.85;
                            playSfx("crash", 0.9);
                        }
                    }
                }

                if (o.mesh.position.z > 15) {
                    scene.remove(o.mesh);
                    activeObstacles.splice(i, 1);
                }
            }

            // Coins (with Magnet pull + Combo streak pitch rise)
            for (let i = activeCoins.length - 1; i >= 0; i--) {
                const c = activeCoins[i];
                c.mesh.position.z += activeSpeed * dt;
                c.mesh.rotation.y += dt * 4.2;

                if (magnetTimer > 0 && !c.collected && c.mesh.position.z > -18 && c.mesh.position.z < 3) {
                    c.mesh.position.x += (playerX - c.mesh.position.x) * Math.min(1, dt * 12);
                    c.mesh.position.y += ((playerY + 1.1) - c.mesh.position.y) * Math.min(1, dt * 12);
                }

                if (!c.collected && !stumbleActive && Math.abs(c.mesh.position.z) < 1.2) {
                    const dx = Math.abs(playerX - c.mesh.position.x);
                    const dy = Math.abs((playerY + 1.0) - c.mesh.position.y);
                    if (dx < 1.1 && dy < 1.5) {
                        c.collected = true;
                        runCoins += 1;
                        comboCount += 1;
                        comboTimer = 2.6;
                        const mult = doubleTimer > 0 ? 2 : 1;
                        score += 18 * mult;
                        playSfx("coin", 0.65, Math.min(1.45, 0.96 + comboCount * 0.035));
                        spawnBurst(c.mesh.position, 0xFFE57F, 8);
                        scene.remove(c.mesh);
                        activeCoins.splice(i, 1);
                        continue;
                    }
                }
                if (c.mesh.position.z > 15) {
                    scene.remove(c.mesh);
                    activeCoins.splice(i, 1);
                }
            }

            // Power-up relics
            for (let i = activePowerups.length - 1; i >= 0; i--) {
                const p = activePowerups[i];
                p.mesh.position.z += activeSpeed * dt;
                p.core.rotation.y += dt * 2.8;
                p.ring.rotation.x += dt * 2.2;
                p.ring.rotation.y -= dt * 1.8;
                p.mesh.position.y = 1.35 + Math.sin(timeElapsed * 4.5 + p.phase) * 0.22;

                if (!stumbleActive && Math.abs(p.mesh.position.z) < 1.25 && Math.abs(playerX - p.mesh.position.x) < 1.15) {
                    if (p.type === "magnet") magnetTimer = POWERUP_DURATIONS.magnet;
                    else if (p.type === "shield") shieldTimer = POWERUP_DURATIONS.shield;
                    else if (p.type === "double") doubleTimer = POWERUP_DURATIONS.double;
                    spawnBurst(p.mesh.position, p.type === "shield" ? 0x4FD1C5 : 0xFFE066, 16);
                    playSfx("powerup", 0.8);
                    scene.remove(p.mesh);
                    activePowerups.splice(i, 1);
                    continue;
                }
                if (p.mesh.position.z > 15) {
                    scene.remove(p.mesh);
                    activePowerups.splice(i, 1);
                }
            }
        }

        // Update dust & bursts
        for (let i = dustParticles.length - 1; i >= 0; i--) {
            const d = dustParticles[i];
            d.life -= rawDt;
            if (d.life <= 0) { scene.remove(d.mesh); d.mesh.material.dispose(); dustParticles.splice(i, 1); }
            else {
                d.mesh.position.y += d.vy * rawDt;
                d.mesh.position.x += d.vx * rawDt;
                d.mesh.position.z += speed * 0.28 * rawDt;
                d.mesh.material.opacity = (d.life / d.maxLife) * 0.55;
                d.mesh.scale.multiplyScalar(1 + rawDt * 1.5);
            }
        }

        for (let i = particleBursts.length - 1; i >= 0; i--) {
            const p = particleBursts[i];
            p.life -= rawDt;
            if (p.life <= 0) { scene.remove(p.mesh); p.mesh.material.dispose(); particleBursts.splice(i, 1); }
            else {
                p.mesh.position.x += p.vx * rawDt;
                p.mesh.position.y += p.vy * rawDt;
                p.mesh.position.z += p.vz * rawDt;
                p.vy -= 10.2 * rawDt;
                p.mesh.material.opacity = p.life / p.maxLife;
            }
        }

        // Dynamic camera FOV warp, lane bank tilt, landing dip & shake
        const targetFov = 63 + Math.max(0, (speed - 31) * 0.36);
        camera.fov += (targetFov - camera.fov) * Math.min(1, rawDt * 4.2);
        camera.updateProjectionMatrix();

        shakePower = Math.max(0, shakePower - rawDt * 2.0);
        const sx = (Math.random() - 0.5) * shakePower;
        const sy = (Math.random() - 0.5) * shakePower;

        camera.position.x += (playerX * 0.56 + sx - camera.position.x) * Math.min(1, rawDt * 6.5);
        camera.position.y += (4.9 + playerY * 0.24 + cameraDip + sy - camera.position.y) * Math.min(1, rawDt * 6.5);
        camera.position.z = 9.7;
        camera.lookAt(playerX * 0.26, 2.0 + playerY * 0.14, -18);

        renderer.render(scene, camera);
        drawSpeedLines(Math.max(0, (speed - 36) / 22));
    }

    // Boot
    syncMuteUi();
    applyQuality(currentQuality);
    resize();
    requestAnimationFrame(animate);
})();
