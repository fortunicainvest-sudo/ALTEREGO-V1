-- Référence du schéma généré par Room (MemoryDatabase.kt). Pas exécuté directement par le
-- code : Room crée ces tables lui-même à partir des entités Kotlin. Ce fichier sert de
-- documentation lisible et de point de vérification en cas d'inspection manuelle via adb.

-- Résout un nom d'app en langage courant ("WhatsApp") vers son package exact, sans dépendre
-- de la mémoire du modèle (qui peut halluciner un nom de package).
CREATE TABLE known_apps (
    packageName  TEXT PRIMARY KEY,
    displayName  TEXT NOT NULL,
    aliasesJson  TEXT,              -- JSON array, ex: ["whatsapp","whats app"]
    lastUsedAt   INTEGER
);

-- Sélecteurs appris par app/écran : les nodeId expirent à chaque find_accessible_elements,
-- mais la structure d'un écran (où est le champ de message, le bouton envoyer) est stable
-- d'une session à l'autre. Accélère et fiabilise les tâches répétées dans la même app.
CREATE TABLE ui_hints (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    packageName       TEXT NOT NULL REFERENCES known_apps(packageName),
    screenKey         TEXT NOT NULL,   -- ex: "chat_thread", "compose", "followers_list"
    elementRole       TEXT NOT NULL,   -- ex: "message_input", "send_button"
    matchClassName    TEXT,
    matchTextPattern  TEXT,
    matchResourceId   TEXT,
    confirmedCount    INTEGER NOT NULL DEFAULT 0,
    lastConfirmedAt   INTEGER,
    UNIQUE(packageName, screenKey, elementRole)
);

-- Tâches demandées par l'utilisateur : permet de répondre "c'est fait" même dans une session
-- suivante, et de reprendre une tâche multi-étapes interrompue en cours de route.
CREATE TABLE tasks (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    description    TEXT NOT NULL,
    status         TEXT NOT NULL DEFAULT 'pending',  -- pending | in_progress | done | failed
    createdAt      INTEGER NOT NULL,
    completedAt    INTEGER,
    resultSummary  TEXT
);

-- Trace courte des actions faites dans le cadre d'une tâche — mémoire de travail pour le
-- modèle, PAS un journal de sécurité (ça reste le rôle d'AuditLogger, séparé et append-only).
CREATE TABLE task_steps (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    taskId         INTEGER NOT NULL REFERENCES tasks(id),
    toolName       TEXT NOT NULL,
    argumentsJson  TEXT,
    resultSummary  TEXT,
    createdAt      INTEGER NOT NULL
);

-- Historique conversationnel en fenêtre glissante (prunable) : pas un stockage illimité,
-- ça tourne sur un téléphone.
CREATE TABLE conversation_turns (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    role       TEXT NOT NULL,     -- "user" | "assistant"
    content    TEXT NOT NULL,
    createdAt  INTEGER NOT NULL
);

-- Faits/préférences durables, libres.
CREATE TABLE preferences (
    key        TEXT PRIMARY KEY,
    value      TEXT NOT NULL,
    updatedAt  INTEGER NOT NULL
);

-- Contacts fréquemment ciblés : répondre à "Maman" sans rescanner toute la liste à chaque fois.
CREATE TABLE contacts (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    packageName      TEXT NOT NULL REFERENCES known_apps(packageName),
    displayName      TEXT NOT NULL,   -- nom tel qu'affiché dans l'app cible
    alias            TEXT,            -- comment l'utilisateur l'appelle ("Maman")
    lastContactedAt  INTEGER,
    UNIQUE(packageName, displayName)
);
