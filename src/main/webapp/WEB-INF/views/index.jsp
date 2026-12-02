<%@ page contentType="text/html; charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="raiz" value="${pageContext.request.contextPath}"/>
<%-- Portada pública de SIVETU: siempre ofrece "Iniciar sesión" y la verificación pública. --%>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>SIVETU - Sistema Digital de Títulos Universitarios</title>
    <meta name="description" content="SIVETU: plataforma para emitir títulos universitarios digitales con firma electrónica y verificarlos públicamente.">
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&amp;display=swap">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="${raiz}/css/global.css?v=3">
    <link rel="stylesheet" href="${raiz}/css/landing.css?v=3">
    <noscript><style>.reveal{opacity:1;transform:none}</style></noscript>
</head>
<body class="landing">

<%-- ===== Barra de navegación pública ===== --%>
<nav class="navbar navbar-expand-lg landing-nav fixed-top" aria-label="Navegación pública">
    <div class="container">
        <a class="navbar-brand landing-marca" href="#inicio">
            <span class="marca-logo"><i class="bi bi-mortarboard-fill"></i></span>
            <span><strong>SIVETU</strong><small>Sistema Digital de Títulos Universitarios</small></span>
        </a>
        <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#menuPublico" aria-controls="menuPublico" aria-expanded="false" aria-label="Abrir menú">
            <i class="bi bi-list"></i>
        </button>
        <div class="collapse navbar-collapse" id="menuPublico">
            <ul class="navbar-nav ms-auto align-items-lg-center gap-lg-1">
                <li class="nav-item"><a class="nav-link" href="#inicio">Inicio</a></li>
                <li class="nav-item"><a class="nav-link" href="#acerca">Acerca de SIVETU</a></li>
                <li class="nav-item"><a class="nav-link" href="#funcionalidades">Funcionalidades</a></li>
                <li class="nav-item ms-lg-2"><a class="btn btn-outline-sv" href="${raiz}/verificar"><i class="bi bi-patch-check"></i> Verificación pública</a></li>
                <li class="nav-item ms-lg-1">
                    <a class="btn btn-sv" href="${raiz}/login"><i class="bi bi-box-arrow-in-right"></i> Iniciar sesión</a>
                </li>
            </ul>
        </div>
    </div>
</nav>

<main>
    <%-- ===== Hero ===== --%>
    <section id="inicio" class="hero">
        <div class="container">
            <div class="row align-items-center g-5">
                <div class="col-lg-6 reveal">
                    <span class="hero-etiqueta"><i class="bi bi-shield-check"></i> Plataforma institucional</span>
                    <h1>Gestiona y verifica títulos universitarios de manera digital y segura.</h1>
                    <p class="hero-texto">SIVETU es una plataforma para emitir títulos universitarios digitales con firma electrónica y permitir que cualquier persona verifique su autenticidad, con datos precisos, acceso seguro y una verificación abierta a cualquier persona.</p>
                    <div class="hero-botones">
                        <a class="btn btn-sv btn-lg" href="${raiz}/login"><i class="bi bi-box-arrow-in-right"></i> Iniciar sesión</a>
                        <a class="btn btn-outline-sv btn-lg" href="${raiz}/verificar"><i class="bi bi-search"></i> Verificar un título</a>
                    </div>
                </div>
                <div class="col-lg-6 reveal">
                    <%-- Composición: documento académico, sello de certificación, escudo y código QR --%>
                    <svg class="hero-ilustracion" viewBox="0 0 520 420" role="img" aria-label="Ilustración de un título universitario digital con sello y código QR">
                        <defs>
                            <linearGradient id="gA" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2563EB"/><stop offset="1" stop-color="#0D9488"/></linearGradient>
                        </defs>
                        <circle cx="260" cy="210" r="190" fill="#DBEAFE" opacity=".55"/>
                        <circle cx="430" cy="90" r="46" fill="#CCFBF1" opacity=".9"/>
                        <rect x="95" y="60" width="300" height="250" rx="16" fill="#fff" stroke="#CBD5E1" stroke-width="2"/>
                        <rect x="95" y="60" width="300" height="46" rx="16" fill="#102A43"/>
                        <rect x="95" y="90" width="300" height="16" fill="#102A43"/>
                        <circle cx="128" cy="83" r="12" fill="url(#gA)"/>
                        <rect x="150" y="76" width="120" height="8" rx="4" fill="#93C5FD"/>
                        <rect x="150" y="89" width="80" height="6" rx="3" fill="#475569"/>
                        <rect x="125" y="130" width="210" height="10" rx="5" fill="#334155"/>
                        <rect x="125" y="152" width="170" height="8" rx="4" fill="#CBD5E1"/>
                        <rect x="125" y="170" width="190" height="8" rx="4" fill="#CBD5E1"/>
                        <rect x="125" y="188" width="140" height="8" rx="4" fill="#CBD5E1"/>
                        <path d="M125 262 q20 -22 36 -4 t34 -6 t30 6" fill="none" stroke="#2563EB" stroke-width="3" stroke-linecap="round"/>
                        <line x1="125" y1="276" x2="235" y2="276" stroke="#94A3B8" stroke-width="2"/>
                        <g transform="translate(300 215)" fill="#102A43">
                            <rect width="70" height="70" rx="6" fill="#fff" stroke="#CBD5E1" stroke-width="2"/>
                            <rect x="8" y="8" width="18" height="18"/><rect x="44" y="8" width="18" height="18"/><rect x="8" y="44" width="18" height="18"/>
                            <rect x="32" y="32" width="8" height="8"/><rect x="46" y="38" width="6" height="6"/><rect x="34" y="50" width="6" height="12"/><rect x="50" y="50" width="12" height="6"/>
                        </g>
                        <g transform="translate(60 245)">
                            <path d="M30 0 L60 12 V38 C60 58 46 70 30 78 C14 70 0 58 0 38 V12 Z" fill="url(#gA)"/>
                            <path d="M17 38 l10 10 l18 -20" fill="none" stroke="#fff" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>
                        </g>
                        <g transform="translate(385 40)">
                            <polygon points="55,0 110,26 55,52 0,26" fill="#102A43"/>
                            <path d="M22 40 v22 c0 10 66 10 66 0 v-22 l-33 16 z" fill="#1E4E79"/>
                            <line x1="105" y1="30" x2="105" y2="64" stroke="#0D9488" stroke-width="4"/>
                            <circle cx="105" cy="68" r="5" fill="#0D9488"/>
                        </g>
                    </svg>
                </div>
            </div>
        </div>
    </section>

    <%-- ===== Acerca de ===== --%>
    <section id="acerca" class="seccion-landing seccion-blanca">
        <div class="container">
            <div class="row align-items-center g-5">
                <div class="col-lg-6 reveal">
                    <p class="seccion-etiqueta">Acerca de SIVETU</p>
                    <h2>Una plataforma dedicada a la emisión de títulos digitales.</h2>
                    <p class="lead-sv">SIVETU reemplaza el trámite manual de emisión de títulos universitarios por un proceso digital: el título se prepara con datos validados, lo firma electrónicamente la autoridad de la universidad y puede verificarse públicamente. Soporta varias universidades sin mezclar su información.</p>
                </div>
                <div class="col-lg-6 reveal">
                    <div class="row g-3">
                        <div class="col-6"><div class="mini-tarjeta"><i class="bi bi-bullseye"></i><span>Precisión</span></div></div>
                        <div class="col-6"><div class="mini-tarjeta"><i class="bi bi-shield-lock"></i><span>Seguridad</span></div></div>
                        <div class="col-6"><div class="mini-tarjeta"><i class="bi bi-globe2"></i><span>Verificabilidad</span></div></div>
                        <div class="col-6"><div class="mini-tarjeta"><i class="bi bi-buildings"></i><span>Varias universidades</span></div></div>
                    </div>
                </div>
            </div>
        </div>
    </section>

    <%-- ===== Funcionalidades (informativas) ===== --%>
    <section id="funcionalidades" class="seccion-landing">
        <div class="container">
            <div class="text-center seccion-encabezado reveal">
                <p class="seccion-etiqueta">Funcionalidades</p>
                <h2>Cómo SIVETU emite y protege un título</h2>
            </div>
            <div class="row g-4">
                <div class="col-md-6 col-lg-4 reveal"><article class="func-tarjeta"><i class="bi bi-file-earmark-text"></i><h3>Emisión digital de títulos</h3><p>El título se prepara, se revisa y se genera como documento digital, sin el trámite manual.</p></article></div>
                <div class="col-md-6 col-lg-4 reveal"><article class="func-tarjeta"><i class="bi bi-check2-square"></i><h3>Datos precisos</h3><p>Validación de los datos y vista previa antes de emitir, para evitar errores en el título.</p></article></div>
                <div class="col-md-6 col-lg-4 reveal"><article class="func-tarjeta"><i class="bi bi-pen"></i><h3>Firma electrónica</h3><p>La autoridad firmante firma el título; si el documento se altera, la verificación lo detecta.</p></article></div>
                <div class="col-md-6 col-lg-4 reveal"><article class="func-tarjeta"><i class="bi bi-buildings"></i><h3>Varias universidades</h3><p>Cada universidad trabaja solo con su información, sin mezclarla con la de otras.</p></article></div>
                <div class="col-md-6 col-lg-4 reveal"><article class="func-tarjeta"><i class="bi bi-search"></i><h3>Verificación pública</h3><p>Cualquier persona puede verificar un título con su código, el QR o el archivo PDF.</p></article></div>
                <div class="col-md-6 col-lg-4 reveal"><article class="func-tarjeta"><i class="bi bi-journal-text"></i><h3>Trazabilidad</h3><p>Cada operación sobre un título queda registrada con quién la realizó y cuándo.</p></article></div>
            </div>
        </div>
    </section>

    <%-- ===== Beneficios ===== --%>
    <section id="beneficios" class="seccion-landing seccion-blanca">
        <div class="container">
            <div class="text-center seccion-encabezado reveal">
                <p class="seccion-etiqueta">Beneficios</p>
                <h2>Por qué utilizar SIVETU</h2>
            </div>
            <div class="row g-4 justify-content-center">
                <div class="col-md-6 col-lg-4 reveal"><div class="benef"><i class="bi bi-collection"></i><div><h3>Información académica centralizada</h3><p>Los datos de universidades, graduados y títulos se encuentran en un mismo lugar.</p></div></div></div>
                <div class="col-md-6 col-lg-4 reveal"><div class="benef"><i class="bi bi-kanban"></i><div><h3>Procesos administrativos organizados</h3><p>Cada rol cuenta con las herramientas que corresponden a sus funciones.</p></div></div></div>
                <div class="col-md-6 col-lg-4 reveal"><div class="benef"><i class="bi bi-laptop"></i><div><h3>Acceso digital a la información</h3><p>Consulta desde cualquier dispositivo con conexión a internet.</p></div></div></div>
                <div class="col-md-6 col-lg-4 reveal"><div class="benef"><i class="bi bi-globe2"></i><div><h3>Consulta pública de títulos</h3><p>Cualquier persona puede consultar un título sin crear una cuenta.</p></div></div></div>
                <div class="col-md-6 col-lg-4 reveal"><div class="benef"><i class="bi bi-clock-history"></i><div><h3>Seguimiento de las operaciones</h3><p>Las acciones realizadas en el sistema quedan registradas para su consulta.</p></div></div></div>
            </div>
        </div>
    </section>

    <%-- ===== Llamada a la acción ===== --%>
    <section id="verificacion" class="cta">
        <div class="container text-center reveal">
            <h2>Conoce una nueva forma de emitir y verificar títulos universitarios.</h2>
            <p>Accede a SIVETU para emitir títulos digitales con firma electrónica, o verifica la autenticidad de un título en segundos.</p>
            <div class="hero-botones justify-content-center">
                <a class="btn btn-claro btn-lg" href="${raiz}/login"><i class="bi bi-box-arrow-in-right"></i> Iniciar sesión</a>
                <a class="btn btn-outline-claro btn-lg" href="${raiz}/verificar"><i class="bi bi-search"></i> Verificar un título</a>
            </div>
        </div>
    </section>
</main>

<footer class="landing-footer">
    <div class="container">
        <div class="row g-4 align-items-start">
            <div class="col-md-6">
                <div class="landing-marca landing-marca-pie">
                    <span class="marca-logo"><i class="bi bi-mortarboard-fill"></i></span>
                    <span><strong>SIVETU</strong><small>Sistema Digital de Títulos Universitarios</small></span>
                </div>
                <p class="pie-texto">Plataforma para la emisión digital y la verificación de títulos universitarios.</p>
            </div>
            <div class="col-md-6">
                <ul class="pie-enlaces">
                    <li><a href="#inicio">Inicio</a></li>
                    <li><a href="#acerca">Acerca de SIVETU</a></li>
                    <li><a href="${raiz}/verificar">Verificación pública</a></li>
                </ul>
            </div>
        </div>
        <p class="pie-derechos">&copy; 2026 SIVETU &middot; Equipo Maravilla. Todos los derechos reservados.</p>
    </div>
</footer>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
<script>
    // Aparición suave al desplazarse (se omite si el visitante prefiere menos movimiento)
    (function () {
        var els = document.querySelectorAll(".reveal");
        if (!("IntersectionObserver" in window) || window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
            els.forEach(function (e) { e.classList.add("visible"); });
            return;
        }
        var o = new IntersectionObserver(function (entradas) {
            entradas.forEach(function (x) { if (x.isIntersecting) { x.target.classList.add("visible"); o.unobserve(x.target); } });
        }, { threshold: .12 });
        els.forEach(function (e) { o.observe(e); });
        // El menú móvil se cierra al elegir una sección
        document.querySelectorAll("#menuPublico a").forEach(function (a) {
            a.addEventListener("click", function () {
                var m = document.getElementById("menuPublico");
                if (m.classList.contains("show")) bootstrap.Collapse.getOrCreateInstance(m).hide();
            });
        });
    })();
</script>
</body>
</html>
