-- Libros ficticios, solo para el perfil de desarrollo
INSERT INTO books (isbn, title, author, description, price, stock, category_id)
SELECT s.isbn, s.title, s.author, s.description, s.price, s.stock, c.id
FROM (VALUES
    ('9780000000011', 'El faro de las mareas', 'Autora de Ejemplo', 'Libro de muestra.', 15.50, 10, 'Novela'),
    ('9780000000028', 'Órbita silenciosa', 'Autor de Ejemplo', 'Libro de muestra.', 18.00, 4, 'Ciencia ficción'),
    ('9780000000035', 'Crónicas de un puerto', 'Autora de Ejemplo', 'Libro de muestra.', 22.90, 0, 'Historia'),
    ('9780000000042', 'La tortuga astronauta', 'Autor de Ejemplo', 'Libro de muestra.', 9.75, 25, 'Infantil')
) AS s (isbn, title, author, description, price, stock, category)
JOIN categories c ON c.name = s.category
ON CONFLICT (isbn) DO NOTHING;
