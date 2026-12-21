package com.cosbeats.music.ui.onboarding

data class MusicLanguageOption(
    val code: String,
    val label: String,
    val scriptHint: String? = null,
)

/**
 * Curated multi-language music catalog and frame-0 artwork seeds for the
 * onboarding experience. Kept independent of the Android UI display locale so
 * selecting Hindi or K-Pop music never rewrites the app's menus.
 */
object OnboardingCatalog {

    val languages: List<MusicLanguageOption> = listOf(
        MusicLanguageOption("en", "English"),
        MusicLanguageOption("hi", "Hindi", "हिन्दी"),
        MusicLanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ"),
        MusicLanguageOption("ta", "Tamil", "தமிழ்"),
        MusicLanguageOption("te", "Telugu", "తెలుగు"),
        MusicLanguageOption("ml", "Malayalam", "മലയാളം"),
        MusicLanguageOption("bn", "Bengali", "বাংলা"),
        MusicLanguageOption("mr", "Marathi", "मराठी"),
        MusicLanguageOption("kn", "Kannada", "ಕನ್ನಡ"),
        MusicLanguageOption("ko", "Korean · K-Pop", "한국어"),
        MusicLanguageOption("ja", "Japanese · J-Pop", "日本語"),
        MusicLanguageOption("es", "Spanish · Latin", "Español"),
        MusicLanguageOption("ar", "Arabic", "العربية"),
        MusicLanguageOption("fr", "French", "Français"),
        MusicLanguageOption("afro", "Afrobeats"),
        MusicLanguageOption("lofi", "Lo-Fi & Instrumental"),
    )

    private val artistsByLanguage: Map<String, List<String>> = mapOf(
        "en" to listOf(
            "Taylor Swift", "The Weeknd", "Dua Lipa", "Billie Eilish", "Drake",
            "Sabrina Carpenter", "Kendrick Lamar", "Ed Sheeran", "Bruno Mars", "Coldplay",
            "SZA", "Arctic Monkeys", "Olivia Rodrigo", "Post Malone", "Lana Del Rey",
            "Tame Impala", "Travis Scott", "Charli xcx", "Harry Styles", "Linkin Park",
        ),
        "hi" to listOf(
            "Arijit Singh", "Pritam", "A.R. Rahman", "Shreya Ghoshal", "Sonu Nigam",
            "Sunidhi Chauhan", "Atif Aslam", "KK", "Amit Trivedi", "Vishal-Shekhar",
            "Jubin Nautiyal", "Sachin-Jigar", "Mohit Chauhan", "Shankar-Ehsaan-Loy",
            "King", "Armaan Malik", "Darshan Raval", "Neha Kakkar", "Anuv Jain", "Prateek Kuhad",
        ),
        "pa" to listOf(
            "Diljit Dosanjh", "AP Dhillon", "Karan Aujla", "Sidhu Moose Wala", "Shubh",
            "Guru Randhawa", "Harrdy Sandhu", "Ammy Virk", "B Praak", "Satinder Sartaaj",
            "Gurdas Maan", "Talwiinder", "Jasmine Sandlas", "Amrinder Gill", "Garry Sandhu",
            "Gippy Grewal", "Babbu Maan", "Wazir Patar",
        ),
        "ta" to listOf(
            "Anirudh Ravichander", "A.R. Rahman", "Ilaiyaraaja", "Yuvan Shankar Raja",
            "Harris Jayaraj", "Sid Sriram", "G.V. Prakash Kumar", "Santhosh Narayanan",
            "Dhanush", "Karthik", "Shreya Ghoshal", "Chinmayi", "Pradeep Kumar",
            "HipHop Tamizha", "Sai Abhyankkar", "Vijay Antony",
        ),
        "te" to listOf(
            "Devi Sri Prasad", "Thaman S", "Anirudh Ravichander", "M.M. Keeravaani",
            "Sid Sriram", "Hesham Abdul Wahab", "Mickey J. Meyer", "S.P. Balasubrahmanyam",
            "Armaan Malik", "Ram Miriyala", "Anurag Kulkarni", "Mangli", "Kala Bhairava",
            "Mani Sharma", "Vivek Sagar", "Sunitha",
        ),
        "ml" to listOf(
            "K.S. Chithra", "K.J. Yesudas", "Sushin Shyam", "Vishnu Vijay",
            "Hesham Abdul Wahab", "Gopi Sundar", "Shaan Rahman", "Deepak Dev",
            "Vineeth Sreenivasan", "Job Kurian", "Thaikkudam Bridge", "Hanumankind",
            "Vidyasagar", "M.G. Sreekumar", "KS Harisankar", "Sithara Krishnakumar",
        ),
        "bn" to listOf(
            "Arijit Singh", "Shreya Ghoshal", "Anupam Roy", "Fossils", "Pritam",
            "Kishore Kumar", "Hemanta Mukherjee", "Rupam Islam", "Nachiketa Chakraborty",
            "Cactus", "Bhoomi", "Somlata Acharyya Chowdhury", "Iman Chakraborty",
            "Pritom Hasan", "Habib Wahid", "Kaushiki Chakraborty",
        ),
        "mr" to listOf(
            "Ajay-Atul", "Avadhoot Gupte", "Shankar Mahadevan", "Asha Bhosle",
            "Lata Mangeshkar", "Bela Shende", "Salil Kulkarni", "Swapnil Bandodkar",
            "Vaishali Samant", "Suresh Wadkar", "Hrishikesh Ranade", "Adarsh Shinde",
            "Sonu Nigam", "Mugdha Vaishampayan", "Mangesh Borgaonkar",
        ),
        "kn" to listOf(
            "Sonu Nigam", "Vijay Prakash", "Rajesh Krishnan", "Sanjith Hegde",
            "Chandan Shetty", "Arjun Janya", "V. Harikrishna", "Charan Raj",
            "B. Ajaneesh Loknath", "Raghu Dixit", "Vasuki Vaibhav", "Shreya Ghoshal",
            "S.P. Balasubrahmanyam", "Ananya Bhat", "Armaan Malik",
        ),
        "ko" to listOf(
            "BTS", "BLACKPINK", "NewJeans", "Stray Kids", "TWICE",
            "Jungkook", "ROSÉ", "aespa", "IU", "SEVENTEEN",
            "LE SSERAFIM", "IVE", "EXO", "ENHYPEN", "TXT",
            "V", "G-DRAGON", "DAY6",
        ),
        "ja" to listOf(
            "YOASOBI", "Kenshi Yonezu", "Fujii Kaze", "Ado", "Official HIGE DANdism",
            "Vaundy", "Mrs. GREEN APPLE", "King Gnu", "LiSA", "Hikaru Utada",
            "RADWIMPS", "Yorushika", "Creepy Nuts", "Eve", "tuki.",
            "Joe Hisaishi", "aimyon", "Koji Tamaki",
        ),
        "es" to listOf(
            "Bad Bunny", "KAROL G", "Feid", "Shakira", "Rauw Alejandro",
            "J Balvin", "Peso Pluma", "Rosalía", "Daddy Yankee", "Maluma",
            "Ozuna", "Myke Towers", "Quevedo", "Bizarrap", "Sebastián Yatra",
            "Morat", "Enrique Iglesias", "Luis Miguel",
        ),
        "ar" to listOf(
            "Amr Diab", "Fairuz", "Nancy Ajram", "Elissa", "Tamer Hosny",
            "Sherine", "Wael Kfoury", "Mohamed Hamaki", "Wegz", "Saad Lamjarred",
            "Kadim Al Sahir", "Hussain Al Jassmi", "Assala", "Cairokee",
            "Balti", "Saint Levant", "Dystinct",
        ),
        "fr" to listOf(
            "Stromae", "Indila", "Aya Nakamura", "Daft Punk", "Maître Gims",
            "Angèle", "Zaz", "Lous and the Yakuza", "Juliette Armanet", "Louane",
            "Soprano", "Dadju", "Mylène Farmer", "Charles Aznavour", "Céline Dion",
            "Clara Luciani", "Justice", "Gims",
        ),
        "afro" to listOf(
            "Burna Boy", "Wizkid", "Rema", "Tems", "Davido",
            "Asake", "Ayra Starr", "Ckay", "Omah Lay", "Fireboy DML",
            "Tiwa Savage", "Kizz Daniel", "Adekunle Gold", "Shatta Wale", "Black Sherif",
            "Victony", "Ruger", "Joeboy",
        ),
        "lofi" to listOf(
            "Lofi Girl", "Nujabes", "Jinsang", "Idealism", "Kudasai",
            "Eevee", "Potsu", "SwuM", "Kupla", "In Love With a Ghost",
            "Hans Zimmer", "Ludovico Einaudi", "Max Richter", "Yiruma", "Ólafur Arnalds",
            "Ryuichi Sakamoto",
        ),
    )

    /**
     * Returns deduplicated curated artists interleaved round-robin across the
     * listener's chosen languages so multiple picks share equal prominence.
     */
    fun artistsForLanguages(selectedCodes: Collection<String>): List<String> {
        val codes = selectedCodes.filter { it in artistsByLanguage }.ifEmpty { listOf("en", "hi") }
        val queues = codes.map { artistsByLanguage[it].orEmpty() }
        val maxLen = queues.maxOfOrNull { it.size } ?: 0
        val out = ArrayList<String>(maxLen * queues.size)
        val seen = HashSet<String>()
        for (idx in 0 until maxLen) {
            for (list in queues) {
                val artist = list.getOrNull(idx) ?: continue
                if (seen.add(artist.trim().lowercase())) {
                    out.add(artist)
                }
            }
        }
        return out
    }

    /** Readable language label hint for mood searches (e.g. "Hindi" for "hi"). */
    fun languageHintForMood(selectedCodes: List<String>): String? {
        val firstNonEnglish = selectedCodes.firstOrNull { it != "en" && it != "lofi" } ?: return null
        return when (firstNonEnglish) {
            "hi" -> "Hindi"
            "pa" -> "Punjabi"
            "ta" -> "Tamil"
            "te" -> "Telugu"
            "ml" -> "Malayalam"
            "bn" -> "Bengali"
            "mr" -> "Marathi"
            "kn" -> "Kannada"
            "ko" -> "K-Pop"
            "ja" -> "J-Pop"
            "es" -> "Latin"
            "ar" -> "Arabic"
            "fr" -> "French"
            "afro" -> "Afrobeats"
            else -> null
        }
    }

    /**
     * Edge-to-edge 16:9 YouTube `mqdefault.jpg` thumbnails (no black letterbox bars)
     * spanning diverse global genres so the onboarding mosaic is populated on Frame 0.
     */
    val mosaicSeedArtworks: List<String> = listOf(
        "https://i.ytimg.com/vi/TUVcZfQe-Kw/mqdefault.jpg", // Levitating
        "https://i.ytimg.com/vi/4NRXx6U8ABQ/mqdefault.jpg", // Blinding Lights
        "https://i.ytimg.com/vi/34Na4j8AVgA/mqdefault.jpg", // Starboy
        "https://i.ytimg.com/vi/oygrmJFKYZY/mqdefault.jpg", // Don't Start Now
        "https://i.ytimg.com/vi/ApXoWvfEYVU/mqdefault.jpg", // Sunflower
        "https://i.ytimg.com/vi/kTJczUoc26U/mqdefault.jpg", // Stay
        "https://i.ytimg.com/vi/IcrbM1l_BoI/mqdefault.jpg", // Wake Me Up
        "https://i.ytimg.com/vi/uJ_1HMAGb4k/mqdefault.jpg", // Riptide
        "https://i.ytimg.com/vi/dX3k_QDnzHE/mqdefault.jpg", // Midnight City
        "https://i.ytimg.com/vi/2Vv-BfVoq4g/mqdefault.jpg", // Perfect
        "https://i.ytimg.com/vi/JRfuAukYTKg/mqdefault.jpg", // Titanium
        "https://i.ytimg.com/vi/hT_nvWreIhg/mqdefault.jpg", // Counting Stars
        "https://i.ytimg.com/vi/DyDfgMOUjCI/mqdefault.jpg", // bad guy
        "https://i.ytimg.com/vi/kffacxfA7G4/mqdefault.jpg", // Baby
        "https://i.ytimg.com/vi/e-ORhEE9VVg/mqdefault.jpg", // Blank Space
        "https://i.ytimg.com/vi/BddP6PYo2gs/mqdefault.jpg", // Kesariya
        "https://i.ytimg.com/vi/xWi8nDUjHGA/mqdefault.jpg", // Tum Hi Ho
        "https://i.ytimg.com/vi/PEM0Vs8jf1w/mqdefault.jpg", // Golden Hour
        "https://i.ytimg.com/vi/H5v3kku4y6Q/mqdefault.jpg", // As It Was
        "https://i.ytimg.com/vi/gdZLi9oWNZg/mqdefault.jpg", // Dynamite
        "https://i.ytimg.com/vi/x8VYWazR5nk/mqdefault.jpg", // Yoru ni Kakeru
        "https://i.ytimg.com/vi/kJQP7kiw5Fk/mqdefault.jpg", // Despacito
        "https://i.ytimg.com/vi/Qc7_zRjH808/mqdefault.jpg", // Cupid
        "https://i.ytimg.com/vi/2ips2mM7Zqw/mqdefault.jpg", // Bang Bang Bang
    )
}
