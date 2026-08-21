# Brandbook — PlanCast

Identidad visual del producto **PlanCast**. Mantenido por la skill `frontend-designer`. Toda pantalla y CSS de `docs/frontend/design/` debe alinearse a este documento.

## Nombre

| Uso | Texto |
|-----|--------|
| Producto | **PlanCast** |
| Tagline (opcional) | Planificá actividades con el clima a favor |

No usar en UI el nombre de la consigna académica ("404 Sol not found").

## Logo

| Asset | Ruta | Uso |
|-------|------|-----|
| Logo principal | [`brand/logo.png`](brand/logo.png) | Auth (panel degradé), pantallas sin navbar |
| Logo navbar | [`brand/logo-navbar.png`](brand/logo-navbar.png) | Navbar de la app autenticada |

### Uso

- En paneles de auth: `logo.png` centrado sobre fondo degradé, tamaño generoso.
- En navbar: `logo-navbar.png` a la izquierda, altura ~32–40px, enlace a Mis Actividades.
- Fondo preferido del logo: navy/azul de marca o blanco limpio; no colocar sobre fondos que restan contraste.
- No distorsionar proporciones; respetar padding alrededor del isotipo.

## Paleta

| Token | Hex | Uso |
|-------|-----|-----|
| **Navy** | `#001840` | Texto fuerte, fondos de marca, degradé oscuro |
| **Blue** | `#0078F0` | Acciones primarias, enlaces activos, acentos |
| **Navy → Blue** | degradé | Panel izquierdo de login/registro |
| Fondo app | `#F5F7FB` | Fondo general autenticado |
| Superficie | `#FFFFFF` | Cards, calendario, formularios |
| Borde | `#D8DEE9` | Separadores, grillas |
| Texto muted | `#5A6577` | Secondary text |
| Destructive | `#E11D48` | Cancelar / errores |

### CSS variables de referencia

```css
--brand-navy: #001840;
--brand-blue: #0078F0;
--brand-gradient: linear-gradient(160deg, #001840 0%, #003a8c 45%, #0078F0 100%);
--primary: #0078F0;
--foreground: #001840;
```

## Tipografía

- Familia: system UI sans (`Segoe UI`, system-ui, sans-serif).
- Títulos: navy (`#001840`), peso 600–700.
- Cuerpo: navy con opacidad plena; meta en muted.

## Componentes de marca

### Navbar (app)

1. Izquierda: logo PlanCast  
2. Centro: Mis Actividades · Explorar · Notificaciones · **Admin** *(solo si el usuario es administrador)*  
3. Derecha: username (abre **popover** debajo con Cerrar sesión)

Sin botón “Salir” en el navbar. Al tocar el username se despliega un popover anclado abajo: cabecera con el username (divider) e ítem “Cerrar sesión” con ícono a la derecha (sin botón rojo).  
Sin enlace “Crear” en el nav central (Crear vive en Mis Actividades).

### Auth split

- Izquierda ~45%: degradé + logo centrado.  
- Derecha: formulario sobre blanco.

### Calendario (Mis Actividades)

- Vista tipo Google Calendar (mes o semana).  
- Eventos coloreados con azul de marca.  
- Botón primario “Crear actividad” arriba a la derecha.

## Tono de copy

- Claro, directo, en español.  
- Orientado a la acción del usuario, no a detalles de implementación.
