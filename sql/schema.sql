-- GAMApp - esquema para Supabase (PostgreSQL)
-- Ejecutar en Supabase > SQL Editor

create table if not exists objetos (
  id          bigserial primary key,
  codigo      varchar(30)  not null unique,
  descripcion varchar(200) not null,
  stock       integer      not null check (stock >= 0)
);

create table if not exists salidas (
  id             bigserial primary key,
  objeto_id      bigint       not null references objetos(id),
  persona        varchar(120) not null,
  dni            varchar(15),
  cantidad       integer      not null check (cantidad > 0),
  descripcion    varchar(200) not null,          -- autocompletada desde objetos
  fecha_retiro   timestamptz  not null default now(),
  fecha_retorno  timestamptz,                    -- se llena al devolver
  check_encargado boolean     not null default false,
  encargado      varchar(120) not null,          -- encargado de turno que valida
  comentarios    varchar(500),
  estado         varchar(20)  not null default 'PENDIENTE'
                 check (estado in ('PENDIENTE','DEVUELTO','CON_INCIDENCIA')),
  constraint salida_requiere_check check (check_encargado = true)
);

create table if not exists devoluciones (
  id               bigserial primary key,
  salida_id        bigint      not null unique references salidas(id),
  cantidad_devuelta integer    not null check (cantidad_devuelta >= 0),
  fecha_retorno    timestamptz not null default now(),
  estado_objeto    varchar(20) not null check (estado_objeto in ('BUENO','DANADO')),
  observaciones    varchar(500),
  recibido_por     varchar(120) not null
);

create table if not exists incidencias (
  id          bigserial primary key,
  salida_id   bigint      not null references salidas(id),
  tipo        varchar(20) not null check (tipo in ('DANADO','NO_RECUPERADO')),
  cantidad    integer     not null check (cantidad > 0),
  detalle     varchar(500),
  fecha       timestamptz not null default now()
);

create index if not exists idx_salidas_estado on salidas(estado);
create index if not exists idx_incidencias_tipo on incidencias(tipo);

-- Datos de ejemplo
insert into objetos (codigo, descripcion, stock) values
  ('HER-001', 'Taladro percutor Bosch 750W', 5),
  ('HER-002', 'Nivel láser rotativo', 3),
  ('HER-003', 'Casco de seguridad blanco', 40),
  ('HER-004', 'Wincha métrica 50 m', 10),
  ('HER-005', 'Amoladora angular 7"', 4)
on conflict (codigo) do nothing;
