package com.planningpoker.modelo;

import java.util.Arrays;
import java.util.List;

public final class CartaPoker {

    public static final List<String> CARTAS_VALIDAS = Arrays.asList(
            "1", "2", "3", "5", "8", "13", "21", "?", "cafe"
    );

    private CartaPoker() {}

    public static boolean ehValida(String carta) {
        return carta != null && CARTAS_VALIDAS.contains(carta);
    }
}
