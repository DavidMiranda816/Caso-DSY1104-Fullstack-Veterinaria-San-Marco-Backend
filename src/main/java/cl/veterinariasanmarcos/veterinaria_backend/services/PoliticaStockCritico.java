package cl.veterinariasanmarcos.veterinaria_backend.services;

import org.springframework.stereotype.Component;

@Component
public class PoliticaStockCritico {

    private final int umbral = 15;

    public boolean esCritico(int stock) {
        return stock <= umbral;
    }

    public int obtenerUmbral() {
        return umbral;
    }
}
