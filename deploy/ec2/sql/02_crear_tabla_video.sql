-- Master Martini · contenido-service
-- Ejecutar dentro de la base master_martini_contenido (USE master_martini_contenido;).
-- Debe coincidir con model/Video.java: Hibernate valida el esquema al arrancar (ddl-auto=validate).
CREATE TABLE video (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    titulo                   VARCHAR(150)  NOT NULL,
    descripcion              VARCHAR(1000) NULL,
    categoria                VARCHAR(50)   NOT NULL,
    video_key                VARCHAR(255)  NOT NULL,
    miniatura_key            VARCHAR(255)  NULL,
    miniatura_predeterminada VARCHAR(30)   NULL,
    vistas                   BIGINT        NOT NULL DEFAULT 0,
    creado_en                DATETIME(6)   NOT NULL,
    actualizado_en           DATETIME(6)   NOT NULL,
    CONSTRAINT pk_video PRIMARY KEY (id),
    CONSTRAINT uq_video_key UNIQUE (video_key),
    -- Las 3 últimas son de la primera versión: se aceptan para no romper videos antiguos.
    CONSTRAINT ck_video_categoria CHECK (categoria IN
        ('Tortas y pasteles',
         'Queques y bizcochos',
         'Postres y flanes',
         'Tartas y kuchenes',
         'Galletas y alfajores',
         'Chocolatería',
         'Cremas y rellenos',
         'Masas de hoja',
         'Panadería',
         'Decoración',
         'Otro',
         'Cremas',
         'Masas de Hoja',
         'Pastelería')),
    CONSTRAINT ck_video_miniatura_predeterminada CHECK (miniatura_predeterminada IS NULL
        OR miniatura_predeterminada IN ('chocolateria', 'crema', 'hojaldre')),
    CONSTRAINT ck_video_vistas CHECK (vistas >= 0)
);
