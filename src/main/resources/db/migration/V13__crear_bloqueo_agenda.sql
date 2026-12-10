CREATE TABLE agenda_bloqueo (
    id TINYINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_agenda_bloqueo_unica CHECK (id = 1)
) ENGINE=InnoDB;

INSERT INTO agenda_bloqueo (id) VALUES (1);
