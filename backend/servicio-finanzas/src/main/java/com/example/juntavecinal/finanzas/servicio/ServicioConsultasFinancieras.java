package com.example.juntavecinal.finanzas.servicio;
import com.example.juntavecinal.finanzas.model.*;
import com.example.juntavecinal.finanzas.repository.RepositorioMovimientos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.YearMonth;
import java.math.BigInteger;
import java.util.*;
@Service
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class ServicioConsultasFinancieras {
    private final RepositorioMovimientos movimientos;
    public ServicioConsultasFinancieras(RepositorioMovimientos movimientos) { this.movimientos=movimientos; }
    public ResumenFinanciero resumir(YearMonth mes,RolUsuario rol) {
        var totales=movimientos.sumarMes(mes);
        Map<String,BigInteger> ingresos=new LinkedHashMap<>(), gastos=new LinkedHashMap<>();
        for(var categoria:movimientos.agruparMes(mes)) {
            (categoria.tipo()==TipoMovimiento.INGRESO?ingresos:gastos).put(categoria.categoria(),categoria.total());
        }
        return new ResumenFinanciero(mes.toString(),totales.ingresos(),totales.gastos(),totales.ingresos().subtract(totales.gastos()),
            ingresos,gastos,rol!=RolUsuario.VECINO,rol==RolUsuario.TESORERIA);
    }
    public PaginaResultados<MovimientoVista> listar(YearMonth mes,int pagina,int tamano) {
        long cantidad=movimientos.contarMes(mes);
        var elementos=movimientos.listarMes(mes,pagina,tamano).stream().map(MovimientoFinanciero::obtenerVista).toList();
        return new PaginaResultados<>(elementos,pagina,tamano,cantidad);
    }
}
