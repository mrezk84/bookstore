-- Con una base creada con locale "C", lower() ignora las letras acentuadas y el orden
-- alfabético las deja al final. La collation ICU hace que no dependa del servidor.
ALTER TABLE books
    ALTER COLUMN title TYPE VARCHAR(200) COLLATE "und-x-icu",
    ALTER COLUMN author TYPE VARCHAR(150) COLLATE "und-x-icu";

ALTER TABLE categories
    ALTER COLUMN name TYPE VARCHAR(50) COLLATE "und-x-icu";
