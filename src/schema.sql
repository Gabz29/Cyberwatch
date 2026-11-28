-- CyberWatch : création de la base MySQL et de la table des événements.
-- À exécuter une seule fois, par exemple :  mysql -u root -p < schema.sql
-- (ou en ouvrant ce fichier dans MySQL Workbench et en l'exécutant).

CREATE DATABASE IF NOT EXISTS cyberwatch
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE cyberwatch;

-- Une seule table pour les 3 types d'événements.
-- Les colonnes propres à un type valent NULL pour les autres types.
CREATE TABLE IF NOT EXISTS security_event (
    id                    INT          NOT NULL PRIMARY KEY,  -- Id de l'événement, fourni par l'application
    event_type            VARCHAR(30)  NOT NULL,              -- LoginFailure, LoginSuccess ou SuspiciousActivity
    ip_address            VARCHAR(45)  NOT NULL,              -- 45 = longueur maximale d'une adresse IPv6
    event_date            VARCHAR(19)  NOT NULL,              -- 'aaaa-mm-jj hh:mm' ou 'aaaa-mm-jj hh:mm:ss', comme dans l'objet Java
    risk_score            INT          NOT NULL,              -- score (0 à 9) au moment de l'enregistrement, utile pour les requêtes SQL

    nb_failure            INT          NULL,                  -- LoginFailure : nombre d'échecs

    username              VARCHAR(100) NULL,                  -- LoginSuccess : identifiant
    outside_working_hours BOOLEAN      NULL,                  -- LoginSuccess : connexion hors horaires
    is_new_device         BOOLEAN      NULL,                  -- LoginSuccess : nouvel appareil

    activity_type         VARCHAR(100) NULL,                  -- SuspiciousActivity : type d'activité
    severity_level        INT          NULL,                  -- SuspiciousActivity : niveau de gravité antivirus
    data_volume_mo        INT          NULL                   -- SuspiciousActivity : volume de données (Mo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Requêtes utiles pour vérifier le contenu de la table (à lancer dans le client MySQL) :
--   SELECT COUNT(*) FROM security_event;
--   SELECT id, event_type, ip_address, event_date, risk_score FROM security_event ORDER BY id DESC LIMIT 10;
--   SELECT event_type, COUNT(*) FROM security_event GROUP BY event_type;
--   SELECT * FROM security_event WHERE risk_score >= 7;
