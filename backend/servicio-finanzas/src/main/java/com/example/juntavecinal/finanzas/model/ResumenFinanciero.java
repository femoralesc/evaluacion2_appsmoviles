package com.example.juntavecinal.finanzas.model;
import java.math.BigInteger;
import java.util.Map;
public record ResumenFinanciero(String mes,BigInteger totalIngresos,BigInteger totalGastos,BigInteger saldo,
    Map<String,BigInteger> ingresosPorCategoria,Map<String,BigInteger> gastosPorCategoria,
    boolean puedeVerDetalle,boolean puedeRegistrar) {}
