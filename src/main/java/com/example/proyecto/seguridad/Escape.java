package com.example.proyecto.seguridad;

/**
 * V01 (XSS) – Escape para datos que van dentro de un texto JavaScript en un atributo HTML,
 * por ejemplo onclick="abrirModalEditar('${esc:js(graduado.nombre)}')".
 * c:out no basta en ese lugar: el navegador deshace las entidades HTML antes de ejecutar el
 * JavaScript, y una comilla en el nombre cerraría el texto. Aquí cada carácter especial se
 * convierte en una secuencia \\uXXXX, que no es especial ni para HTML ni para JavaScript.
 * Se usa desde las JSP con la función esc:js (WEB-INF/tlds/escape.tld).
 */
public final class Escape {

    private Escape() {
    }

    public static String js(Object valor) {
        if (valor == null) {
            return "";
        }
        String s = valor.toString();
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '.' || c == ',' || c == '-' || c == '_' || c == '@'
                    || c == ':' || c == '/') {
                sb.append(c);
            } else {
                sb.append(String.format("\\u%04x", (int) c));
            }
        }
        return sb.toString();
    }
}
