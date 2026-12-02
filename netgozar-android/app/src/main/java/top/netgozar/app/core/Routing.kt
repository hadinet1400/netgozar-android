package top.netgozar.app.core

/**
 * پریست‌های مسیریابی — همان دامنه‌هایی که نسخهٔ ویندوز دارد.
 * هر آیتم: (شناسه، برچسب فارسی، برچسب انگلیسی، دامنه‌ها)
 */
object RoutingPresets {

    data class Preset(val id: String, val fa: String, val en: String, val domains: List<String>)

    val traffic: List<Preset> = listOf(
        Preset(
            "telegram", "تلگرام", "Telegram", listOf(
                "domain:telegram.org", "domain:t.me", "domain:telegra.ph",
                "domain:telesco.pe", "domain:tdesktop.com"
            )
        ),
        Preset(
            "youtube", "یوتیوب", "YouTube", listOf(
                "domain:youtube.com", "domain:youtu.be", "domain:googlevideo.com",
                "domain:ytimg.com", "domain:youtube-nocookie.com"
            )
        ),
        Preset(
            "instagram", "اینستاگرام", "Instagram", listOf(
                "domain:instagram.com", "domain:cdninstagram.com", "domain:facebook.com",
                "domain:fbcdn.net", "domain:fb.com"
            )
        ),
        Preset(
            "gaming", "بازی", "Gaming", listOf(
                "domain:steampowered.com", "domain:steamcommunity.com", "domain:steamstatic.com",
                "domain:epicgames.com", "domain:riotgames.com", "domain:playvalorant.com",
                "domain:ea.com", "domain:battle.net", "domain:blizzard.com",
                "domain:playstation.net", "domain:xboxlive.com"
            )
        ),
        Preset(
            "ads", "مسدودسازی تبلیغات", "Block ads", listOf(
                "domain:doubleclick.net", "domain:googleadservices.com",
                "domain:googlesyndication.com", "domain:adservice.google.com",
                "domain:taboola.com", "domain:outbrain.com", "domain:yektanet.com",
                "domain:mediaad.org", "domain:najva.com", "domain:tavoos.net"
            )
        )
    )

    val telegram: List<String> get() = traffic.first { it.id == "telegram" }.domains
    val youtube: List<String> get() = traffic.first { it.id == "youtube" }.domains
    val instagram: List<String> get() = traffic.first { it.id == "instagram" }.domains
    val gaming: List<String> get() = traffic.first { it.id == "gaming" }.domains
    val ads: List<String> get() = traffic.first { it.id == "ads" }.domains

    /**
     * دامنه‌های پرکاربرد ایرانی برای اتصال مستقیم.
     * عمداً از geosite استفاده نمی‌شود: فایل geosite.dat همراه برنامه نیست و
     * اگر در کانفیگ به آن ارجاع داده شود، هستهٔ Xray اصلاً بالا نمی‌آید.
     */
    val iran: List<String> = listOf(
        "regexp:\\.ir$",
        "domain:digikala.com", "domain:divar.ir", "domain:torob.com", "domain:basalam.com",
        "domain:snapp.ir", "domain:tapsi.ir", "domain:alopeyk.com", "domain:snappfood.ir",
        "domain:aparat.com", "domain:filmnet.ir", "domain:namava.ir", "domain:filimo.com",
        "domain:varzesh3.com", "domain:zoomit.ir", "domain:yjc.ir", "domain:irna.ir",
        "domain:mehrnews.com", "domain:isna.ir", "domain:hamshahrionline.ir",
        "domain:bale.ai", "domain:eitaa.com", "domain:rubika.ir", "domain:splus.ir",
        "domain:shad.ir", "domain:balad.ir", "domain:neshan.org", "domain:mahex.com",
        "domain:shaparak.ir", "domain:zarinpal.com", "domain:pay.ir", "domain:idpay.ir",
        "domain:sep.shaparak.ir", "domain:asanpardakht.ir", "domain:behpardakht.com",
        "domain:tejaratbank.ir", "domain:bankmellat.ir", "domain:bmi.ir", "domain:bsi.ir",
        "domain:sb24.ir", "domain:refah-bank.ir", "domain:postbank.ir", "domain:parsian-bank.ir",
        "domain:mci.ir", "domain:irancell.ir", "domain:rightel.ir", "domain:my.irancell.ir",
        "domain:samandehi.ir", "domain:irnic.ir", "domain:nic.ir", "domain:adsl.tci.ir",
        "domain:gov.ir", "domain:ut.ac.ir", "domain:sharif.ir", "domain:aut.ac.ir",
        "domain:sanjesh.org", "domain:azmoon.org", "domain:medu.ir", "domain:behdasht.gov.ir",
        "domain:time.ir", "domain:badnava.com", "domain:blogfa.com", "domain:persianblog.ir",
        "domain:iranintl.com", "domain:radiofarda.com", "domain:manoto.news",
        "domain:digiato.com", "domain:gadgetnews.net", "domain:honarnews.com",
        "domain:salalam.com", "domain:ding.ir", "domain:okala.com", "domain:modiseh.com",
        "domain:bamilo.com", "domain:cafebazaar.ir", "domain:myket.ir", "domain:sibapp.com",
        // ---- CDN و سرویس‌های وابستهٔ ایرانی (بدون پسوند .ir) ----
        "domain:dkstatics.com", "domain:digikalastatic.com", "domain:divarcdn.com",
        "domain:aparatcdn.com", "domain:cdnaparat.com", "domain:aparat.ir",
        "domain:filimocdn.com", "domain:filmnetcdn.com", "domain:v3hcdn.com",
        "domain:varzesh3cdn.com", "domain:zoomitcdn.com", "domain:yjc.ir",
        "domain:basalamstatic.com", "domain:okala.ir", "domain:snapp.cab",
        "domain:tapsi.co", "domain:alopeyk.ir", "domain:hamrah-mechanic.com",
        "domain:azki.com", "domain:digify.ir", "domain:shad.ir", "domain:bale.ai",
        "domain:eitaa.com", "domain:neshan.org", "domain:sibapp.ir", "domain:myket.com",
        "domain:cafebazaar.com", "domain:balad.ir", "domain:torob.ir",
        // ---- بانک‌ها و درگاه‌های پرداخت ----
        "domain:shaparak.com", "domain:zarinpal.ir", "domain:pay.ir", "domain:idpay.com",
        "domain:behpardakht.ir", "domain:asanpardakht.com", "domain:sep.ir",
        "domain:banksepah.ir", "domain:bankmelli.ir", "domain:banktejarat.ir",
        "domain:bankmaskan.ir", "domain:bankkeshavarzi.ir", "domain:blubank.com",
        "domain:bank-saderat.ir", "domain:enbank.ir", "domain:shahr-bank.ir",
        // ---- اپراتورها و خدمات دولتی ----
        "domain:mci.ir", "domain:irancell.ir", "domain:rightel.ir", "domain:samandehi.ir",
        "domain:irnic.ir", "domain:nic.ir", "domain:gov.ir", "domain:sanjesh.org",
        "domain:azmoon.org", "domain:medu.ir", "domain:time.ir", "domain:blogfa.com",
        "domain:persianblog.ir", "domain:digiato.com", "domain:gadgetnews.net",
        "domain:salalam.com", "domain:ding.ir", "domain:modiseh.com",
        // ---- تبلیغات و ردیاب‌های داخلی (برای سرعت بیشتر مستقیم) ----
        "domain:yektanet.com", "domain:mediaad.org", "domain:najva.com", "domain:tavoos.net"
    )
}

/** بازی‌های آماده برای حالت بازی */
object GameCatalog {
    data class Game(
        val id: String,
        val fa: String,
        val en: String,
        val emoji: String,
        val domains: List<String>,
        val packages: List<String> = emptyList()
    )

    val all: List<Game> = listOf(
        Game("pubg", "پابجی موبایل", "PUBG Mobile", "🎯",
            listOf("domain:pubg.com", "domain:pubgmobile.com", "domain:krafton.com"),
            listOf("com.tencent.ig", "com.pubg.krmobile", "com.rekoo.pubgm", "com.vng.pubgmobile")),
        Game("cod", "کال آو دیوتی", "Call of Duty", "🔫",
            listOf("domain:callofduty.com", "domain:activision.com", "domain:demonware.net"),
            listOf("com.activision.callofduty.shooter", "com.activision.callofduty.warzone",
                "com.garena.game.codm", "com.tencent.tmgp.cod")),
        Game("valorant", "والورانت", "Valorant", "🎮",
            listOf("domain:playvalorant.com", "domain:riotgames.com", "domain:rgl.gg"),
            listOf("com.riotgames.league.valorant", "com.riotgames.league.valorantcw")),
        Game("cs2", "کانتر استرایک ۲", "CS2", "💣",
            listOf("domain:counter-strike.net", "domain:valvesoftware.com", "domain:steamcommunity.com"),
            listOf("com.valvesoftware.android.steam.community")),
        Game("fortnite", "فورتنایت", "Fortnite", "🏗",
            listOf("domain:fortnite.com", "domain:epicgames.com", "domain:unrealengine.com"),
            listOf("com.epicgames.fortnite", "com.epicgames.portal")),
        Game("dota2", "دوتا ۲", "Dota 2", "⚔",
            listOf("domain:dota2.com", "domain:valvesoftware.com", "domain:steamcommunity.com"),
            emptyList()),
        Game("lol", "لیگ آو لجندز", "League of Legends", "🛡",
            listOf("domain:leagueoflegends.com", "domain:riotgames.com", "domain:rgl.gg"),
            listOf("com.riotgames.league.wildrift", "com.riotgames.league.teamfighttactics")),
        Game("apex", "اپکس لجندز", "Apex Legends", "🚀",
            listOf("domain:ea.com", "domain:origin.com", "domain:easports.com"),
            listOf("com.ea.gp.apexlegendsmobilefps")),
        Game("minecraft", "ماینکرفت", "Minecraft", "🟩",
            listOf("domain:minecraft.net", "domain:mojang.com"),
            listOf("com.mojang.minecraftpe")),
        Game("freefire", "فری فایر", "Free Fire", "🔥",
            listOf("domain:garena.com", "domain:freefiremobile.com", "domain:ff.garena.com"),
            listOf("com.dts.freefireth", "com.dts.freefiremax")),
        Game("clash", "کلش آو کلنز", "Clash of Clans", "🏰",
            listOf("domain:supercell.com", "domain:clashofclans.com"),
            listOf("com.supercell.clashofclans")),
        Game("brawl", "براول استارز", "Brawl Stars", "⭐",
            listOf("domain:supercell.com", "domain:brawlstars.com"),
            listOf("com.supercell.brawlstars")),
        Game("roblox", "رابلاکس", "Roblox", "🧱",
            listOf("domain:roblox.com", "domain:rbxcdn.com"),
            listOf("com.roblox.client")),
        Game("amongus", "اونگ آس", "Among Us", "👽",
            listOf("domain:innersloth.com", "domain:amongus.com"),
            listOf("com.innersloth.spacemafia"))
    )

    /** بازی‌هایی که روی همین گوشی نصب هستند (بر اساس نام بسته) */
    fun installed(): List<Game> {
        val ctx = top.netgozar.app.core.AppState.context() ?: return emptyList()
        val pm = ctx.packageManager
        return all.filter { g ->
            g.packages.any { pkg ->
                try { pm.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
            }
        }
    }

    fun byId(id: String): Game? = all.firstOrNull { it.id == id }

    /** دامنه‌های بازی انتخابی + دامنه‌های دستی */
    fun directDomains(): List<String> {
        val out = mutableListOf<String>()
        byId(Prefs.gameId)?.let { out.addAll(it.domains) }
        out.addAll(Rules.split(Prefs.gameExtra).domain)
        return out.distinct()
    }
}

/** تجزیهٔ خطوط قوانین به دامنه و آی‌پی — همان قاعدهٔ نسخهٔ ویندوز */
object Rules {
    data class Split(val domain: List<String>, val ip: List<String>)

    private val ipRe = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(/\\d{1,2})?$")
    private val domainRe = Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")

    fun split(text: String): Split {
        val domain = mutableListOf<String>()
        val ip = mutableListOf<String>()
        text.split('\n', ',', ';').forEach { raw ->
            val v = raw.trim()
            if (v.isEmpty() || v.startsWith("#")) return@forEach
            // geoip:/geosite: فایل دادهٔ همراه برنامه لازم دارند و بدون آن‌ها
            // هستهٔ Xray بالا نمی‌آید؛ پس هرگز وارد کانفیگ نمی‌شوند.
            if (v.startsWith("geoip:") || v.startsWith("geosite:")) return@forEach
            when {
                ipRe.matches(v) -> ip.add(v)
                v.contains(":") -> domain.add(v)
                domainRe.matches(v) -> domain.add("domain:$v")
                else -> domain.add(v)
            }
        }
        return Split(domain.distinct(), ip.distinct())
    }

    /** خطوطی که قرار است به کاربر نشان داده شود */
    fun lines(text: String): List<String> = split(text).domain + split(text).ip
}
