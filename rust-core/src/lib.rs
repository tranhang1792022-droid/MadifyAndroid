use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jlong, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use std::sync::atomic::{AtomicBool, AtomicI32, AtomicU64, Ordering};

static ADBLOCK_ENABLED: AtomicBool = AtomicBool::new(true);
static BLOCKED_COUNT: AtomicU64 = AtomicU64::new(0);
static EMBER_MINUTES: AtomicI32 = AtomicI32::new(15);
static MEMORY_LIMIT_MB: AtomicI32 = AtomicI32::new(512);
static DNS_PROVIDER_IDX: AtomicI32 = AtomicI32::new(1); // 0=System, 1=Cloudflare, 2=AdGuard, 3=Quad9, 4=Google

const AD_DOMAINS: &[&str] = &[
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "ads.youtube.com",
    "ads.pubmatic.com",
    "adnxs.com",
    "rubiconproject.com",
    "openx.net",
    "criteo.com",
    "taboola.com",
    "outbrain.com",
    "scorecardresearch.com",
    "quantserve.com",
    "ads.facebook.com",
    "an.facebook.com",
    "pixel.facebook.com",
    "analytics.tiktok.com",
    "ads.tiktok.com",
    "ad.doubleclick.net",
    "stats.g.doubleclick.net",
    "www.google-analytics.com",
    "ssl.google-analytics.com",
    "hotjar.com",
    "mixpanel.com",
    "appsflyer.com",
    "adjust.com",
    "branch.io",
    "amazon-adsystem.com",
    "media.net",
    "popads.net",
    "propellerads.com",
    "exoclick.com",
    "juicyads.com",
    // Shopee / TikTok Shop popup & affiliate redirects
    "shope.ee",
    "shp.ee",
    "shopee.vn",
    "s.shopee.vn",
    "affiliate.shopee.vn",
    "vt.tiktok.com",
    "vm.tiktok.com",
    "shop.tiktok.com",
    "tiktokv.com",
    // Online gambling / betting
    "kubet",
    "kubet77",
    "jun88",
    "hi88",
    "new88",
    "789bet",
    "shbet",
    "f8bet",
    "mb66",
    "okvip",
    "8xbet",
    "sunwin",
    "go88",
    "hitclub",
    "b52club",
    "rikvip",
    "taixiu",
    "nhacai",
    "188bet",
    "w88",
    "m88",
    "fb88",
    "fun88",
    "bk8",
    "vn88",
    "sbobet",
];

const BLOCKED_KEYWORDS: &[&str] = &[
    "shopee",
    "shope.ee",
    "shp.ee",
    "tiktokshop",
    "shop.tiktok",
    "kubet",
    "jun88",
    "hi88",
    "new88",
    "789bet",
    "shbet",
    "f8bet",
    "mb66",
    "okvip",
    "8xbet",
    "sunwin",
    "go88",
    "hitclub",
    "b52",
    "rikvip",
    "taixiu",
    "tai-xiu",
    "xocdia",
    "nhacai",
    "ca-cuoc",
    "cacuoc",
    "casino",
    "bet88",
    "188bet",
    "w88",
    "m88",
    "fb88",
    "fun88",
    "bk8",
    "vn88",
    "lode",
    "lo-de",
    "slot-no-hu",
    "nohu",
];

fn extract_host(url: &str) -> &str {
    let without_scheme = url
        .strip_prefix("https://")
        .or_else(|| url.strip_prefix("http://"))
        .unwrap_or(url);
    let host_port = without_scheme.split('/').next().unwrap_or("");
    host_port.split(':').next().unwrap_or("")
}

fn is_ad_host(host: &str, full_url: &str) -> bool {
    let h = host.to_ascii_lowercase();
    for &domain in AD_DOMAINS {
        if h == domain || h.ends_with(&format!(".{}", domain)) {
            return true;
        }
    }
    let u = full_url.to_ascii_lowercase();
    for &kw in BLOCKED_KEYWORDS {
        if u.contains(kw) {
            return true;
        }
    }
    false
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_shouldBlockUrl(
    mut env: JNIEnv,
    _class: JClass,
    url: JString,
) -> jboolean {
    if !ADBLOCK_ENABLED.load(Ordering::Relaxed) {
        return JNI_FALSE;
    }
    let url_str: String = match env.get_string(&url) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    let host = extract_host(&url_str);
    if is_ad_host(host, &url_str) {
        BLOCKED_COUNT.fetch_add(1, Ordering::Relaxed);
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_getBlockedCount(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    BLOCKED_COUNT.load(Ordering::Relaxed) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_setAdblockEnabled(
    _env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) {
    ADBLOCK_ENABLED.store(enabled == JNI_TRUE, Ordering::Relaxed);
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_isAdblockEnabled(
    _env: JNIEnv,
    _class: JClass,
) -> jboolean {
    if ADBLOCK_ENABLED.load(Ordering::Relaxed) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_getEmberMinutes(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    EMBER_MINUTES.load(Ordering::Relaxed)
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_setEmberMinutes(
    _env: JNIEnv,
    _class: JClass,
    minutes: jint,
) {
    let clamped = minutes.clamp(5, 60);
    EMBER_MINUTES.store(clamped, Ordering::Relaxed);
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_getMemoryLimitMb(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    MEMORY_LIMIT_MB.load(Ordering::Relaxed)
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_setMemoryLimitMb(
    _env: JNIEnv,
    _class: JClass,
    mb: jint,
) {
    MEMORY_LIMIT_MB.store(mb.clamp(128, 4096), Ordering::Relaxed);
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_getDnsProviderIndex(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    DNS_PROVIDER_IDX.load(Ordering::Relaxed)
}

#[no_mangle]
pub extern "system" fn Java_com_madify_browser_RustCore_setDnsProviderIndex(
    _env: JNIEnv,
    _class: JClass,
    idx: jint,
) {
    DNS_PROVIDER_IDX.store(idx.clamp(0, 4), Ordering::Relaxed);
}
