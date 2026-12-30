import java.util.Properties

plugins { id("com.android.application") }

// Quem ja testa tem o nome e a chave antigos: com -PnomeAntigo a versao nova instala por cima.
val nomeAntigo = project.hasProperty("nomeAntigo")

// Chave propria, exigida pela Play Store. Enquanto ela nao existe, vale a chave da depuracao.
val assinatura = rootProject.file("ferramentas/assinatura/assinatura.properties").takeIf { it.exists() }
    ?.let { arquivo -> Properties().apply { arquivo.inputStream().use(::load) } }

// Chave Pix das doacoes e o nome que o banco mostra, em UTF-8.
val pix = Properties().apply {
    rootProject.file("ferramentas/doacao/pix.properties").takeIf { it.exists() }
        ?.let { arquivo -> arquivo.reader(Charsets.UTF_8).use { load(it) } }
}

android {
    namespace = "br.com.meguia"
    compileSdk = 37

    defaultConfig {
        // O nome br.com.meguia ja e de outro aplicativo na Play Store.
        applicationId = if (nomeAntigo) "br.com.meguia" else "br.com.meguia.camera"
        minSdk = 29
        targetSdk = 36
        versionCode = 37
        versionName = "0.37"
        // Endereco da planilha das sugestoes. Sem ele, o texto vai pelo WhatsApp.
        val caixa = rootProject.file("ferramentas/sugestao/endereco.txt").takeIf { it.exists() }?.readText()?.trim().orEmpty()
        buildConfigField("String", "CAIXA_DE_SUGESTAO", "\"$caixa\"")
        // Chave Pix das doacoes e o nome que o banco mostra. Sem o arquivo, o botao de doacao nao aparece.
        buildConfigField("String", "PIX_CHAVE", "\"${pix.getProperty("chave", "").trim()}\"")
        buildConfigField("String", "PIX_NOME", "\"${pix.getProperty("nome", "").trim()}\"")
        // Muitos celulares baratos ainda usam Android de 32 bits.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    if (assinatura != null) {
        signingConfigs.create("propria") {
            storeFile = rootProject.file(assinatura.getProperty("arquivo"))
            storePassword = assinatura.getProperty("senha")
            keyAlias = assinatura.getProperty("nome")
            keyPassword = assinatura.getProperty("senha")
        }
    }
    // site: o arquivo baixado do site, que se atualiza sozinho. loja: para a Play Store, que proibe isso.
    flavorDimensions += "origem"
    productFlavors {
        create("site") {
            dimension = "origem"
            // Onde o aplicativo procura versao nova. So vale na montagem com a chave propria: com outra
            // chave, o Android recusaria o arquivo. Quem fizer outro aplicativo com este codigo troca o
            // endereco pelo do proprio projeto.
            val lancamentos = if (nomeAntigo || assinatura == null) "" else "https://github.com/maxwellro/me-guia/releases"
            buildConfigField("String", "LANCAMENTOS", "\"$lancamentos\"")
        }
        create("loja") {
            dimension = "origem"
            buildConfigField("String", "LANCAMENTOS", "\"\"")
        }
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        release {
            // Sem a chave propria, vale a da depuracao.
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (assinatura != null && !nomeAntigo) "propria" else "debug")
        }
    }

}

dependencies {
    val camerax = "1.7.0"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("androidx.camera:camera-video:$camerax")
    implementation("androidx.activity:activity-ktx:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    // Modelos de rosto e de corpo dentro do aplicativo: funcionam sem internet.
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")
    implementation("com.google.mlkit:face-mesh-detection:16.0.0-beta3")

    testImplementation("junit:junit:4.13.2")
}