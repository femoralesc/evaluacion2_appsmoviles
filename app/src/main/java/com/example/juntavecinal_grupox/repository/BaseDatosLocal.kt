package com.example.juntavecinal_grupox.repository

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

class BaseDatosLocal(contexto: Context, nombre: String = "junta_local.db") :
    SQLiteOpenHelper(contexto,File(contexto.noBackupFilesDir,nombre).absolutePath,null,2) {
    override fun onCreate(base: SQLiteDatabase) {
        base.execSQL("CREATE TABLE sesion (id INTEGER PRIMARY KEY CHECK(id=1), entorno TEXT NOT NULL, identidad TEXT NOT NULL, usuario TEXT NOT NULL, rol TEXT NOT NULL, contenido BLOB NOT NULL)")
        base.execSQL("CREATE TABLE cache (entorno TEXT NOT NULL, usuario TEXT NOT NULL, rol TEXT NOT NULL, recurso TEXT NOT NULL, contenido BLOB NOT NULL, actualizada_en INTEGER NOT NULL, PRIMARY KEY(entorno,usuario,rol,recurso))")
        base.execSQL("CREATE INDEX cache_por_fecha ON cache(actualizada_en)")
        base.execSQL("CREATE TABLE reintentos (entorno TEXT NOT NULL, identidad TEXT NOT NULL, operacion TEXT NOT NULL, huella TEXT NOT NULL, clave TEXT NOT NULL, PRIMARY KEY(entorno,identidad,operacion,huella))")
    }
    override fun onUpgrade(base: SQLiteDatabase, anterior: Int, nueva: Int) {
        // Una versión de caché incompatible se descarta; Supabase conserva los datos oficiales.
        base.execSQL("DROP TABLE IF EXISTS cache");base.execSQL("DROP TABLE IF EXISTS sesion");base.execSQL("DROP TABLE IF EXISTS reintentos")
        onCreate(base)
    }
}
