import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

fun textoConfiguracion(valor: String) = "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val direccionDesarrollo = providers.gradleProperty("DIRECCION_BACKEND").orElse("10.0.2.2")
val direccionEvaluacion = providers.gradleProperty("DIRECCION_BACKEND").orElse("127.0.0.1")
val raizRepositorio = rootProject.projectDir.parentFile
val propiedadesFirma = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("../configuracion-firma.properties")).asText.orNull?.let { load(it.reader()) }
}
val datosFirmaCompletos = listOf("FIRMA_ALMACEN","FIRMA_ALIAS","FIRMA_CONTRASENA_ALMACEN","FIRMA_CONTRASENA_CLAVE").all {
    !propiedadesFirma.getProperty(it).isNullOrBlank() && propiedadesFirma.getProperty(it)!="COMPLETAR_LOCALMENTE"
}
val almacenFirma = propiedadesFirma.getProperty("FIRMA_ALMACEN")?.let { raizRepositorio.resolve(it) }
val comprobarFirmaEvaluacion = tasks.register("comprobarFirmaEvaluacion") {
    val preparada = datosFirmaCompletos
    val almacen = almacenFirma
    doLast {
        check(preparada && almacen?.isFile==true) {
            "Recupera la firma privada original en firma/ y configuracion-firma.properties, en la raíz del repositorio."
        }
    }
}
tasks.configureEach { if(name=="preEvaluacionBuild") dependsOn(comprobarFirmaEvaluacion) }

android {
    namespace = "com.example.juntavecinal_grupox"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.juntavecinal_grupox"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "1.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "PERMITIR_HTTP_LOCAL", "false")
    }

    signingConfigs {
        if(datosFirmaCompletos) create("firmaEvaluacion") {
            storeFile = almacenFirma
            storeType = "PKCS12"
            storePassword = propiedadesFirma.getProperty("FIRMA_CONTRASENA_ALMACEN")
            keyAlias = propiedadesFirma.getProperty("FIRMA_ALIAS")
            keyPassword = propiedadesFirma.getProperty("FIRMA_CONTRASENA_CLAVE")
        }
    }
    buildTypes {
        debug {
            buildConfigField("boolean", "PERMITIR_HTTP_LOCAL", "true")
            buildConfigField("String", "URL_USUARIOS", textoConfiguracion(providers.gradleProperty("URL_USUARIOS").orElse("http://${direccionDesarrollo.get()}:8081").get()))
            buildConfigField("String", "URL_RESERVAS", textoConfiguracion(providers.gradleProperty("URL_RESERVAS").orElse("http://${direccionDesarrollo.get()}:8080").get()))
            buildConfigField("String", "URL_FINANZAS", textoConfiguracion(providers.gradleProperty("URL_FINANZAS").orElse("http://${direccionDesarrollo.get()}:8082").get()))
        }
        release {
            buildConfigField("String", "URL_USUARIOS", textoConfiguracion(providers.gradleProperty("URL_USUARIOS").orElse("").get()))
            buildConfigField("String", "URL_RESERVAS", textoConfiguracion(providers.gradleProperty("URL_RESERVAS").orElse("").get()))
            buildConfigField("String", "URL_FINANZAS", textoConfiguracion(providers.gradleProperty("URL_FINANZAS").orElse("").get()))
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
        create("evaluacion") {
            initWith(getByName("release"))
            // La optimización selectiva heredada rompe la compatibilidad entre Kotlin y OkHttp.
            optimization { enable = false }
            applicationIdSuffix = ".evaluacion"
            versionNameSuffix = "-evaluacion"
            isDebuggable = false
            signingConfig = signingConfigs.findByName("firmaEvaluacion")
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "PERMITIR_HTTP_LOCAL", "true")
            buildConfigField("String", "URL_USUARIOS", textoConfiguracion(providers.gradleProperty("URL_USUARIOS").orElse("http://${direccionEvaluacion.get()}:8081").get()))
            buildConfigField("String", "URL_RESERVAS", textoConfiguracion(providers.gradleProperty("URL_RESERVAS").orElse("http://${direccionEvaluacion.get()}:8080").get()))
            buildConfigField("String", "URL_FINANZAS", textoConfiguracion(providers.gradleProperty("URL_FINANZAS").orElse("http://${direccionEvaluacion.get()}:8082").get()))
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:5.3.0")
    implementation("com.google.code.gson:gson:2.13.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")

    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0-rc02")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.6.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
