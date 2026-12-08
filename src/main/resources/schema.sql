-- TurboExam: esquema de la base de datos
CREATE DATABASE IF NOT EXISTS turboexam CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE turboexam;

CREATE TABLE IF NOT EXISTS asignatura (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nombre VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS examen (
  id INT AUTO_INCREMENT PRIMARY KEY,
  asignatura_id INT NOT NULL,
  fecha DATE NOT NULL,
  descripcion VARCHAR(200) NOT NULL DEFAULT '',
  FOREIGN KEY (asignatura_id) REFERENCES asignatura(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS documento (
  id INT AUTO_INCREMENT PRIMARY KEY,
  asignatura_id INT NOT NULL,
  nombre VARCHAR(200) NOT NULL,
  texto LONGTEXT NOT NULL,
  resumen LONGTEXT NULL,
  FOREIGN KEY (asignatura_id) REFERENCES asignatura(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS cuestionario (
  id INT AUTO_INCREMENT PRIMARY KEY,
  documento_id INT NOT NULL,
  titulo VARCHAR(250) NOT NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (documento_id) REFERENCES documento(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS pregunta (
  id INT AUTO_INCREMENT PRIMARY KEY,
  cuestionario_id INT NOT NULL,
  enunciado TEXT NOT NULL,
  opcion_a TEXT NOT NULL,
  opcion_b TEXT NOT NULL,
  opcion_c TEXT NOT NULL,
  opcion_d TEXT NOT NULL,
  correcta TINYINT NOT NULL, -- 0=A, 1=B, 2=C, 3=D
  FOREIGN KEY (cuestionario_id) REFERENCES cuestionario(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS resultado (
  id INT AUTO_INCREMENT PRIMARY KEY,
  cuestionario_id INT NOT NULL,
  fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  aciertos INT NOT NULL,
  total INT NOT NULL,
  FOREIGN KEY (cuestionario_id) REFERENCES cuestionario(id) ON DELETE CASCADE
);
