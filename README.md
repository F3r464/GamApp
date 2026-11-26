# GAMApp – Control de inventario físico (GAMSUR S.R.L.)

Java 17 + Spring Boot 3 + Supabase (PostgreSQL). Interfaz web incluida en `src/main/resources/static`.

## 1. Base de datos (Supabase)
1. Crear proyecto en supabase.com.
2. SQL Editor → pegar y ejecutar `sql/schema.sql` (crea tablas y 5 objetos de ejemplo).
3. Project Settings → Database → **Connection string → Session pooler** (recomendado en Render, usa IPv4).
   - `DATABASE_URL` = `jdbc:postgresql://aws-0-REGION.pooler.supabase.com:5432/postgres?sslmode=require`
   - `DATABASE_USER` = `postgres.TU_PROJECT_REF`
   - `DATABASE_PASSWORD` = tu contraseña de base de datos

## 2. Ejecutar en local
```bash
export DATABASE_URL='jdbc:postgresql://...:5432/postgres?sslmode=require'
export DATABASE_USER='postgres.xxxx'
export DATABASE_PASSWORD='****'
mvn spring-boot:run        # http://localhost:8080
```

## 3. Desplegar en Render (la opción correcta para Java)
1. Subir esta carpeta a un repositorio de GitHub.
2. Render → New → Web Service → conectar el repo (detecta el `Dockerfile`) o usar Blueprint con `render.yaml`.
3. Cargar las 3 variables de entorno de arriba.
4. Deploy. La URL pública será `https://gamapp.onrender.com` (el plan gratuito "duerme" tras 15 min sin uso; el primer acceso tarda ~1 min).

> **Netlify no ejecuta Java.** Solo aloja sitios estáticos/funciones JS. Para usarlo habría que reescribir el backend en JavaScript. Para tu informe, Render es suficiente.

## 4. Capturas para el informe
| Sección | Qué capturar |
|---|---|
| 10.1 a) | Pestaña "10.1 Registro de salida" abierta |
| 10.1 b–c | Persona llenada y objeto seleccionado |
| 10.1 d | Campo descripción autocompletado |
| 10.1 e | Fecha y hora de retiro |
| 10.1 f | Check del encargado marcado (y el error al intentar guardar sin marcarlo) |
| 10.1 g | Mensaje "Salida N° X guardada" + fila en Supabase → Table Editor → `salidas` |
| 10.1 h | Vista previa de impresión (constancia) |
| 10.2 a–b | Pestaña devoluciones con la lista de pendientes |
| 10.2 c–e | Formulario de devolución con cantidad y observaciones |
| 10.2 f–g | Mensaje de éxito + tabla `devoluciones` en Supabase con `salida_id` |
| 10.3 | Pestaña Dañados/perdidos con incidencias (devolver una salida con estado "Dañado" y otra con cantidad menor) |

## Reglas implementadas
- No se guarda una salida sin el **check del encargado de turno** (validado en backend y con `CHECK` en la BD).
- No se retira más que el stock disponible (fila bloqueada con `FOR UPDATE`).
- La descripción se toma de la BD, no del usuario.
- Cada devolución se vincula 1:1 con su salida (`salida_id unique`).
- Devolución dañada o con cantidad menor → incidencia `DANADO` / `NO_RECUPERADO`.

## Pendiente (ya lo mencionas en tu sección 11.3)
Sin login ni roles: cualquiera con la URL puede operar. Para producción agregar autenticación (Spring Security o Supabase Auth) y no exponer la URL públicamente.
