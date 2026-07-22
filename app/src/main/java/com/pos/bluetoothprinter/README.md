# 🖨️ Cronchy Printer

**App Android que conecta una aplicación no-code (AppSheet) con una impresora térmica Bluetooth para imprimir tickets de cocina y recibos de venta mediante comandos ESC/POS.**

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Language-Java-orange?logo=openjdk&logoColor=white)
![Build](https://img.shields.io/badge/Build-Gradle-02303A?logo=gradle&logoColor=white)
![Protocol](https://img.shields.io/badge/Protocol-ESC%2FPOS-blue)

---

## 📌 El problema

**Cronchy - Churros y Helados** gestiona sus pedidos con una aplicación construida en **AppSheet** (plataforma no-code). AppSheet resuelve muy bien la captura de pedidos y el manejo de datos, pero tiene una limitación: **no puede comunicarse con hardware**, como una impresora térmica Bluetooth.

Sin una solución, cada ticket de cocina y cada recibo tendría que escribirse o gestionarse a mano, generando errores y demoras en el servicio.

**Cronchy Printer** cierra esa brecha: es una app Android que actúa de puente entre AppSheet y la impresora, recibiendo los datos del pedido y traduciéndolos a comandos que la impresora entiende.

---

## ⚙️ Cómo funciona

El flujo completo, desde que se registra un pedido hasta que sale el papel:

```mermaid
flowchart LR
    A[AppSheet<br/>registra el pedido] -->|deep link<br/>cronchyprinter://...| B[Cronchy Printer<br/>app Android]
    B --> C[Parseo de<br/>parámetros de la URI]
    C --> D[EscPosHelper<br/>construye bytes ESC/POS]
    D -->|Bluetooth| E[Impresora térmica<br/>80mm]
    E --> F[🧾 Ticket impreso]
```

1. En AppSheet, una acción dispara un **deep link** con todos los datos del pedido codificados en la URL.
2. Android abre Cronchy Printer con ese enlace (`Intent.ACTION_VIEW`).
3. La app **parsea los parámetros** de la URI, separando las listas de productos.
4. `EscPosHelper` traduce esos datos a un arreglo de **bytes ESC/POS** con el formato correcto.
5. Los bytes se envían por **Bluetooth** a la impresora, que imprime el ticket.

---

## ✨ Características

- **Integración no-code → hardware:** conecta AppSheet con una impresora física sin necesidad de servicios en la nube ni intermediarios.
- **Dos formatos de ticket:**
    - 🍳 **Ticket de cocina:** producto, helado, cantidad, toppings y restricciones de azúcar. Optimizado para que el personal prepare el pedido.
    - 🧾 **Recibo de cliente:** producto, cantidad, precio, subtotal, impuestos y total.
- **Auto-conexión inteligente:** guarda la última impresora usada y se reconecta automáticamente al recibir un pedido, sin intervención del usuario.
- **Manejo de permisos moderno:** compatible con el modelo de permisos Bluetooth en runtime de Android 12+ (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`).
- **Impresión asíncrona:** la comunicación Bluetooth corre en un hilo aparte para no bloquear la interfaz.
- **Papel de 80mm:** formato de 48 caracteres por línea, con alineación de columnas calculada.

---

## 🏗️ Arquitectura

El proyecto separa responsabilidades en clases con un rol claro:

| Clase | Responsabilidad |
|-------|-----------------|
| `MainActivity` | Punto de entrada. Recibe el deep link, gestiona permisos, orquesta la conexión y decide qué ticket imprimir. |
| `EscPosHelper` | Traduce los datos del pedido a bytes ESC/POS. Contiene la lógica de formato de cada tipo de ticket. |
| `BluetoothPrinterManager` | Maneja la conexión Bluetooth (singleton): conectar, desconectar y enviar bytes a la impresora. |
| `DeviceAdapter` | Adapter del `RecyclerView` que lista los dispositivos Bluetooth emparejados. |
| `PrinterPreferences` | Persiste la impresora seleccionada para la auto-conexión en futuros pedidos. |

---

## 🔗 Formato del deep link

La app se activa con dos esquemas según el tipo de ticket. Las listas de detalle (productos, cantidades, etc.) viajan como parámetros separados por el carácter `|`.

**Ticket de cocina:**
```
cronchyprinter://print?cliente=Juan&ventaId=0042&producto=Waffle|Crepe&cantidad=2|1&helado=Vainilla|Fresa&toppings=Choco|Arequipe&azucar=Sin Azucar|-
```

**Recibo de cliente:**
```
cronchyprinter://printreceipt?negocio=Cronchy&ventaId=0042&producto=Waffle|Crepe&cantidad=2|1&precio=8000|6000&subtotal=14000&total=14000
```

> **Detalle técnico:** al separar las listas se usa `split("\\|", -1)`. El `-1` conserva los elementos vacíos finales; sin él, si los últimos ítems no traen valor (por ejemplo, un producto sin restricción de azúcar), el arreglo llegaría más corto y las columnas se desalinearían contra la lista de productos.

---

## 🛠️ Tecnologías

- **Java** — lenguaje principal
- **Android SDK** — `AppCompatActivity`, `RecyclerView`, manejo de `Intent` y deep links
- **Bluetooth Classic API** — comunicación con la impresora
- **ESC/POS** — protocolo estándar de impresoras térmicas de punto de venta
- **Gradle (Kotlin DSL)** — sistema de build
- **AppSheet** — origen de los datos (integración externa)

---

## 🚀 Cómo compilar

Requisitos: Android Studio y un dispositivo/emulador con Android 8.0 (API 26) o superior.

```bash
# Clonar el repositorio
git clone https://github.com/wijimenezz/CronchyPrinter.git

# Abrir la carpeta en Android Studio y dejar que sincronice Gradle,
# o compilar desde la terminal:
./gradlew assembleDebug
```

Para usarlo con una impresora real: empareja la impresora Bluetooth desde los ajustes del sistema, ábrela una vez en la app y selecciónala de la lista. A partir de ahí, la auto-conexión se encarga del resto.

---

## 📸 Capturas

> _Espacio para capturas de la app y de tickets impresos reales._

| Pantalla principal | Ticket de cocina | Recibo de cliente |
|:---:|:---:|:---:|
| _(captura)_ | _(captura)_ | _(captura)_ |

---

## 👤 Autor

**Wilson Jiménez** — Desarrollador Fullstack

Proyecto nacido de una necesidad real de **Cronchy - Churros y Helados**, mi negocio de churros y helados en Fusagasugá, Colombia. Un ejemplo de cómo el software a la medida puede resolver problemas concretos de un negocio pequeño.

- GitHub: [@wijimenezz](https://github.com/wijimenezz)