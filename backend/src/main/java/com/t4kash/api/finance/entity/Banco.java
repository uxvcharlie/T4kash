package com.t4kash.api.finance.entity;

/** Bancos a los que se puede transferir un retiro. Agregar uno pide ampliar ck_metodos_cobro_banco. */
public enum Banco {
    BAC("BAC"),
    BANPRO("Banpro"),
    LAFISE("LAFISE"),
    FICOHSA("Ficohsa"),
    BDF("BDF"),
    AVANZ("Avanz"),
    ATLANTIDA("Atlántida");

    private final String nombre;

    Banco(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }
}
