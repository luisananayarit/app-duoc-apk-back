-- Master Martini · amplía las categorías de video (tabla ya creada en RDS).
-- Se ejecuta con ampliar-categorias.sh. Se puede repetir.
USE master_martini_contenido;

ALTER TABLE video DROP CHECK ck_video_categoria;

ALTER TABLE video ADD CONSTRAINT ck_video_categoria CHECK (categoria IN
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
         'Pastelería'));
