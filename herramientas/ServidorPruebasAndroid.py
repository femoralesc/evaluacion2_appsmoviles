"""Servidor HTTP simulado para PruebasFlujoRemoto; no usa datos ni claves reales."""
import argparse
import json
import socket
import threading
import uuid
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

perfil = {"idUsuario": "00000000-0000-0000-0000-000000000001", "nombreUsuario": "vecino", "nombre": "Vecina de prueba", "rol": "VECINO"}
reservas = []
avisos = []
candado = threading.RLock()
conexion_disponible = True
permitir_control = False


class ManejadorPruebas(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self, formato, *argumentos):
        pass

    def responder(self, codigo, datos=None):
        cuerpo = json.dumps(datos, ensure_ascii=False).encode("utf-8") if datos is not None else b""
        self.send_response(codigo)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(cuerpo)))
        self.send_header("Connection", "close")
        self.close_connection = True
        self.end_headers()
        if cuerpo:
            self.wfile.write(cuerpo)

    def procesar(self):
        global conexion_disponible
        ruta = urlsplit(self.path)
        print(self.command, ruta.path, flush=True)
        longitud = int(self.headers.get("Content-Length", "0"))
        if longitud > 100000:
            return self.responder(400, {"mensaje": "Solicitud demasiado extensa."})
        datos = json.loads(self.rfile.read(longitud)) if longitud else {}
        if permitir_control and self.command == "POST" and ruta.path.startswith("/__pruebas/"):
            if ruta.path == "/__pruebas/reiniciar":
                reservas.clear()
                avisos.clear()
                conexion_disponible = True
                if datos.get("sembrar"):
                    reservas.append({"id": str(uuid.uuid4()), "idSolicitante": perfil["idUsuario"],
                                     "nombreSolicitante": perfil["nombre"], "fecha": "2026-12-20", "hora": "09:00",
                                     "motivo": "Reserva guardada", "estado": "PENDIENTE", "version": 0})
                    avisos.append({"id": str(uuid.uuid4()), "titulo": "Aviso guardado", "mensaje": "Datos de prueba para la caché.",
                                   "creadoEn": datetime.now(timezone.utc).isoformat(), "leidoEn": None})
            elif ruta.path == "/__pruebas/conexion":
                conexion_disponible = bool(datos["disponible"])
            elif ruta.path == "/__pruebas/actualizar" and reservas:
                reservas[0]["motivo"] = "Reserva actualizada"
            else:
                return self.responder(404)
            return self.responder(200, {"listo": True})
        if not conexion_disponible:
            self.close_connection = True
            self.connection.shutdown(socket.SHUT_RDWR)
            self.connection.close()
            return
        if self.command == "POST" and ruta.path == "/api/v1/sesiones":
            if datos.get("nombreUsuario") != "vecino" or datos.get("contrasena") != "clave-prueba":
                return self.responder(401, {"mensaje": "Credenciales de prueba incorrectas."})
            return self.responder(200, {"tokenAcceso": "prueba-acceso", "tokenRenovacion": "prueba-renovacion", "perfil": perfil, "expiraEnSegundos": 3600})
        if self.headers.get("Authorization") != "Bearer prueba-acceso":
            return self.responder(401, {"mensaje": "Falta la sesión de prueba."})
        if ruta.path == "/api/v1/sesiones/actual" and self.command == "DELETE":
            return self.responder(204)
        if ruta.path == "/api/v1/usuarios/actual":
            return self.responder(200, perfil)
        if ruta.path == "/api/v1/disponibilidad":
            return self.responder(200, {"fecha": parse_qs(ruta.query)["fecha"][0], "bloques": [{"hora": hora, "disponible": True} for hora in ("09:00", "11:00", "13:00", "15:00", "16:00", "18:30")]})
        if ruta.path == "/api/v1/reservas" and self.command == "POST":
            reserva = {"id": str(uuid.uuid4()), "idSolicitante": perfil["idUsuario"], "nombreSolicitante": perfil["nombre"],
                       "fecha": datos["fecha"], "hora": datos["hora"], "motivo": datos["motivo"], "estado": "PENDIENTE", "version": 0}
            reservas.append(reserva)
            avisos.append({"id": str(uuid.uuid4()), "titulo": "Solicitud recibida", "mensaje": "Se recibió " + datos["motivo"],
                           "creadoEn": datetime.now(timezone.utc).isoformat(), "leidoEn": None})
            return self.responder(201, reserva)
        if ruta.path in ("/api/v1/reservas", "/api/v1/avisos") and self.command == "GET":
            elementos = reservas if ruta.path.endswith("reservas") else avisos
            pagina = int(parse_qs(ruta.query).get("pagina", [0])[0])
            tamano = int(parse_qs(ruta.query).get("tamano", [20])[0])
            return self.responder(200, {"elementos": elementos[pagina * tamano:(pagina + 1) * tamano], "pagina": pagina,
                                       "totalElementos": len(elementos), "noLeidos": sum(aviso["leidoEn"] is None for aviso in avisos)})
        if ruta.path.startswith("/api/v1/avisos/") and self.command == "PATCH":
            identificador = ruta.path.split("/")[4]
            modificados = 0
            for aviso in avisos:
                if identificador == "lectura" or aviso["id"] == identificador:
                    if aviso["leidoEn"] is None:
                        aviso["leidoEn"] = datetime.now(timezone.utc).isoformat()
                        modificados += 1
                    if identificador != "lectura":
                        return self.responder(200, aviso)
            return self.responder(200, {"actualizados": modificados}) if identificador == "lectura" else self.responder(404, {"mensaje": "No se encontró el aviso."})
        if ruta.path == "/api/v1/finanzas/resumen":
            return self.responder(200, {"totalIngresos": 0, "totalGastos": 0, "saldo": 0, "ingresosPorCategoria": {},
                                       "gastosPorCategoria": {}, "puedeVerDetalle": False, "puedeRegistrar": False})
        self.responder(404, {"mensaje": "Ruta no implementada por el servidor de prueba."})

    def do_GET(self):
        with candado:
            self.procesar()

    do_POST = do_GET
    do_PATCH = do_GET
    do_DELETE = do_GET


if __name__ == "__main__":
    argumentos = argparse.ArgumentParser(description=__doc__)
    argumentos.add_argument("--puertos", nargs=3, type=int, default=[8081, 8080, 8082])
    argumentos.add_argument("--permitir-control", action="store_true", help="Habilita controles de fallos solo en el servidor local de pruebas.")
    opciones = argumentos.parse_args()
    permitir_control = opciones.permitir_control
    servidores = []
    try:
        for puerto in opciones.puertos:
            servidor = ThreadingHTTPServer(("127.0.0.1", puerto), ManejadorPruebas)
            servidores.append(servidor)
        for servidor in servidores:
            threading.Thread(target=servidor.serve_forever, daemon=True).start()
        print("Servidores simulados listos. Usa únicamente cuentas de prueba.", flush=True)
        threading.Event().wait()
    except KeyboardInterrupt:
        pass
    finally:
        for servidor in servidores:
            servidor.server_close()
