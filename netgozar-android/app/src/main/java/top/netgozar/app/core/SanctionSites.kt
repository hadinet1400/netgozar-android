package top.netgozar.app.core

/**
 * سایت‌های تحریمی — سرویس‌هایی که IP ایران را مسدود می‌کنند یا در ایران
 * فیلتر هستند. فهرست پایه داخل برنامه است و سایت می‌تواند از
 * app-config.php کلید sanctionSites فهرست تازه‌تر بدهد.
 */
object SanctionSites {

    data class Site(
        val nameFa: String,
        val nameEn: String,
        val domain: String,
        val cat: String
    )

    val categories: List<Pair<String, String>> = listOf(
        "social" to "شبکه‌های اجتماعی",
        "ai" to "هوش مصنوعی",
        "dev" to "توسعه و کد",
        "stream" to "فیلم و موسیقی",
        "game" to "بازی",
        "pay" to "پرداخت و بانک",
        "work" to "کار و ابزار",
        "news" to "خبر و رسانه"
    )

    private fun s(fa: String, en: String, d: String, c: String) = Site(fa, en, d, c)

    val builtin: List<Site> = listOf(
        // شبکه‌های اجتماعی
        s("توییتر / ایکس", "X (Twitter)", "x.com", "social"),
        s("فیسبوک", "Facebook", "facebook.com", "social"),
        s("اینستاگرام", "Instagram", "instagram.com", "social"),
        s("یوتیوب", "YouTube", "youtube.com", "social"),
        s("تلگرام", "Telegram", "telegram.org", "social"),
        s("واتس‌اپ", "WhatsApp", "whatsapp.com", "social"),
        s("ردیت", "Reddit", "reddit.com", "social"),
        s("لینکدین", "LinkedIn", "linkedin.com", "social"),
        s("دیسکورد", "Discord", "discord.com", "social"),
        s("تیک‌تاک", "TikTok", "tiktok.com", "social"),
        s("پینترست", "Pinterest", "pinterest.com", "social"),
        s("تامبلر", "Tumblr", "tumblr.com", "social"),

        // هوش مصنوعی
        s("چت‌جی‌پی‌تی", "ChatGPT", "chatgpt.com", "ai"),
        s("اوپن‌ای‌آی", "OpenAI", "openai.com", "ai"),
        s("کلود", "Claude", "claude.ai", "ai"),
        s("جمینای", "Gemini", "gemini.google.com", "ai"),
        s("میجورنی", "Midjourney", "midjourney.com", "ai"),
        s("کاپایلوت", "Copilot", "copilot.microsoft.com", "ai"),
        s("پرپلکسیتی", "Perplexity", "perplexity.ai", "ai"),
        s("هاگینگ‌فیس", "Hugging Face", "huggingface.co", "ai"),
        s("گروک", "Grok", "grok.com", "ai"),
        s("دیپ‌سیک", "DeepSeek", "deepseek.com", "ai"),

        // توسعه و کد
        s("گیت‌هاب", "GitHub", "github.com", "dev"),
        s("گیت‌لب", "GitLab", "gitlab.com", "dev"),
        s("استک‌اورفلو", "Stack Overflow", "stackoverflow.com", "dev"),
        s("نوپم", "npm", "npmjs.com", "dev"),
        s("پای‌پای", "PyPI", "pypi.org", "dev"),
        s("داکرهاب", "Docker Hub", "hub.docker.com", "dev"),
        s("ورسل", "Vercel", "vercel.com", "dev"),
        s("نتلیفای", "Netlify", "netlify.com", "dev"),
        s("کلاودفلر", "Cloudflare", "cloudflare.com", "dev"),
        s("دیجیتال‌اوشن", "DigitalOcean", "digitalocean.com", "dev"),
        s("آمازون", "Amazon AWS", "aws.amazon.com", "dev"),
        s("مایکروسافت آژور", "Azure", "azure.microsoft.com", "dev"),
        s("گوگل کلود", "Google Cloud", "cloud.google.com", "dev"),
        s("فایربیس", "Firebase", "firebase.google.com", "dev"),

        // فیلم و موسیقی
        s("نتفلیکس", "Netflix", "netflix.com", "stream"),
        s("اسپاتیفای", "Spotify", "spotify.com", "stream"),
        s("ساندکلود", "SoundCloud", "soundcloud.com", "stream"),
        s("دیزر", "Deezer", "deezer.com", "stream"),
        s("پرایم ویدیو", "Prime Video", "primevideo.com", "stream"),
        s("دیزنی پلاس", "Disney+", "disneyplus.com", "stream"),
        s("اپل موزیک", "Apple Music", "music.apple.com", "stream"),
        s("تویچ", "Twitch", "twitch.tv", "stream"),

        // بازی
        s("استیم", "Steam", "steampowered.com", "game"),
        s("اپیک گیمز", "Epic Games", "epicgames.com", "game"),
        s("ریوت", "Riot Games", "riotgames.com", "game"),
        s("پلی‌استیشن", "PlayStation", "playstation.com", "game"),
        s("ایکس‌باکس", "Xbox", "xbox.com", "game"),
        s("باتل‌نت", "Battle.net", "battle.net", "game"),
        s("ای‌ای", "EA", "ea.com", "game"),
        s("راک‌استار", "Rockstar", "rockstargames.com", "game"),
        s("ماینکرفت", "Minecraft", "minecraft.net", "game"),

        // پرداخت و بانک
        s("پی‌پال", "PayPal", "paypal.com", "pay"),
        s("استرایپ", "Stripe", "stripe.com", "pay"),
        s("وایزر", "Wise", "wise.com", "pay"),
        s("پیونیر", "Payoneer", "payoneer.com", "pay"),
        s("کوین‌بیس", "Coinbase", "coinbase.com", "pay"),
        s("بایننس", "Binance", "binance.com", "pay"),
        s("کریپتو دات کام", "Crypto.com", "crypto.com", "pay"),
        s("ریولات", "Revolut", "revolut.com", "pay"),
        s("اسکریل", "Skrill", "skrill.com", "pay"),
        s("نتبلر", "Neteller", "neteller.com", "pay"),

        // کار و ابزار
        s("گوگل", "Google", "google.com", "work"),
        s("جی‌میل", "Gmail", "mail.google.com", "work"),
        s("درایو", "Google Drive", "drive.google.com", "work"),
        s("مایکروسافت", "Microsoft", "microsoft.com", "work"),
        s("آفیس ۳۶۵", "Office 365", "office.com", "work"),
        s("اوت‌لوک", "Outlook", "outlook.com", "work"),
        s("اپل", "Apple", "apple.com", "work"),
        s("آی‌کلود", "iCloud", "icloud.com", "work"),
        s("زوم", "Zoom", "zoom.us", "work"),
        s("اسلک", "Slack", "slack.com", "work"),
        s("نوشن", "Notion", "notion.so", "work"),
        s("تریلو", "Trello", "trello.com", "work"),
        s("فیگما", "Figma", "figma.com", "work"),
        s("کانوا", "Canva", "canva.com", "work"),
        s("دراپ‌باکس", "Dropbox", "dropbox.com", "work"),
        s("ادوبی", "Adobe", "adobe.com", "work"),
        s("ویکیمدیا", "Wikipedia", "wikipedia.org", "work"),

        // خبر و رسانه
        s("بی‌بی‌سی", "BBC", "bbc.com", "news"),
        s("سی‌ان‌ان", "CNN", "cnn.com", "news"),
        s("نیویورک تایمز", "NY Times", "nytimes.com", "news"),
        s("رویترز", "Reuters", "reuters.com", "news"),
        s("گاردین", "The Guardian", "theguardian.com", "news"),
        s("مدیوم", "Medium", "medium.com", "news"),
        s("کورا", "Quora", "quora.com", "news")
    )

    /** فهرست سایت + هر چیزی که کاربر دستی اضافه کرده */
    fun all(custom: List<String>): List<Site> {
        val extra = custom.mapNotNull { raw ->
            val d = raw.trim().removePrefix("http://").removePrefix("https://")
                .substringBefore('/').removePrefix("www.")
            if (d.isEmpty() || !d.contains('.')) null
            else if (builtin.any { it.domain == d }) null
            else Site(d, d, d, "custom")
        }
        return builtin + extra
    }

    fun domains(custom: List<String>): List<String> =
        all(custom).map { "domain:${it.domain}" }.distinct()
}
