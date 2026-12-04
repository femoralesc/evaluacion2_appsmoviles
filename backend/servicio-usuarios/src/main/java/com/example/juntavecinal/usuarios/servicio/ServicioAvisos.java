package com.example.juntavecinal.usuarios.servicio;

import com.example.juntavecinal.usuarios.model.*;
import com.example.juntavecinal.usuarios.repository.RepositorioAvisos;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.util.UUID;

@Service
public class ServicioAvisos {
    private final RepositorioAvisos repositorio;
    private final PreparadorAvisos preparador;
    private final ServicioPerfiles perfiles;
    private final ObjectMapper conversor;
    public ServicioAvisos(RepositorioAvisos repositorio,PreparadorAvisos preparador,ServicioPerfiles perfiles,ObjectMapper conversor) {
        this.repositorio=repositorio;this.preparador=preparador;this.perfiles=perfiles;this.conversor=conversor;
    }
    @Transactional
    public ConfirmacionEvento recibir(String origen,SolicitudEvento evento) {
        var preparacion=preparador.preparar(origen,evento);
        String datos=conversor.writeValueAsString(evento.datos());
        if(!repositorio.registrarEvento(origen,evento,datos)) {
            if(!repositorio.coincideEvento(origen,evento,datos)) throw new FalloServicio(HttpStatus.CONFLICT,"EVENTO_REUTILIZADO","El identificador del evento ya corresponde a otros datos.");
            return new ConfirmacionEvento(evento.idEvento(),origen,false);
        }
        for(var destinatario:repositorio.resolverDestinatarios(preparacion)) repositorio.guardarAviso(origen,evento.idEvento(),destinatario,preparacion);
        return new ConfirmacionEvento(evento.idEvento(),origen,true);
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public BandejaAvisos listar(UUID usuario,int pagina,int tamano,boolean soloNoLeidos) {
        perfiles.obtenerPerfilActivo(usuario);
        if(pagina<0 || tamano<1 || tamano>100) throw new FalloServicio(HttpStatus.BAD_REQUEST,"PAGINACION_INVALIDA","La paginación no es válida.");
        return new BandejaAvisos(repositorio.listar(usuario,pagina,tamano,soloNoLeidos),pagina,tamano,
            repositorio.contar(usuario,soloNoLeidos),repositorio.contar(usuario,true));
    }
    @Transactional
    public AvisoVista marcarLeido(UUID usuario,UUID aviso) {
        perfiles.obtenerPerfilActivo(usuario);
        return repositorio.marcarLeido(usuario,aviso).orElseThrow(()->new FalloServicio(HttpStatus.NOT_FOUND,"AVISO_NO_ENCONTRADO","No se encontró el aviso."));
    }
    @Transactional
    public ResultadoLectura marcarTodos(UUID usuario) {
        perfiles.obtenerPerfilActivo(usuario);
        return new ResultadoLectura(repositorio.marcarTodos(usuario));
    }
}
