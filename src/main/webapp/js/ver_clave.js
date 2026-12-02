// Botón «Mostrar / Ocultar» junto a cada campo de contraseña de la página.
// Solo cambia cómo se ve el campo en este navegador; no envía nada al servidor.
(function () {
    function agregar(campo) {
        if (campo.dataset.verClave === "listo") return;
        campo.dataset.verClave = "listo";

        const envoltura = document.createElement("span");
        envoltura.className = "ver-clave";
        campo.parentNode.insertBefore(envoltura, campo);
        envoltura.appendChild(campo);

        const boton = document.createElement("button");
        boton.type = "button";
        boton.className = "ver-clave-boton";
        boton.textContent = "Mostrar";
        boton.setAttribute("aria-label", "Mostrar contraseña");
        boton.setAttribute("aria-pressed", "false");
        boton.addEventListener("click", function () {
            const visible = campo.type === "password";
            campo.type = visible ? "text" : "password";
            boton.textContent = visible ? "Ocultar" : "Mostrar";
            boton.setAttribute("aria-label", visible ? "Ocultar contraseña" : "Mostrar contraseña");
            boton.setAttribute("aria-pressed", String(visible));
            campo.focus();
        });
        envoltura.appendChild(boton);
    }

    const estilo = document.createElement("style");
    estilo.textContent =
        ".ver-clave{position:relative;display:block;width:100%}" +
        ".ver-clave input{width:100%;padding-right:84px !important;box-sizing:border-box}" +
        ".ver-clave-boton{position:absolute;right:6px;top:50%;transform:translateY(-50%);" +
        "border:0;background:transparent;color:#2563EB;font-weight:600;cursor:pointer;padding:4px 8px;font-size:.85em}" +
        ".ver-clave-boton:hover,.ver-clave-boton:focus{text-decoration:underline}";
    document.head.appendChild(estilo);

    function iniciar() {
        document.querySelectorAll('input[type="password"]').forEach(agregar);
    }
    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", iniciar);
    } else {
        iniciar();
    }
})();
