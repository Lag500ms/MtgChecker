CREATE TABLE collections (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    account_id VARCHAR(36) NOT NULL,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT fk_collections_account FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE CASCADE,
    CONSTRAINT uk_collections_account_name UNIQUE (account_id, name)
);

INSERT INTO roles (id, name, description, is_system, created_at, updated_at)
SELECT '00000000-0000-0000-0000-000000000001', 'ADMIN', 'System Administrator with full access to all APIs', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE lower(name) = 'admin');

INSERT INTO roles (id, name, description, is_system, created_at, updated_at)
SELECT '00000000-0000-0000-0000-000000000002', 'USER', 'Standard User - Can view cards and manage collections', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE lower(name) = 'user');

INSERT INTO role_permissions (role_id, permission)
SELECT role_id,
       CASE permission
           WHEN 'INVENTORY_VIEW' THEN 'COLLECTION_VIEW'
           ELSE 'COLLECTION_MANAGE'
       END
FROM role_permissions
WHERE permission IN ('INVENTORY_VIEW', 'INVENTORY_MANAGE')
ON CONFLICT DO NOTHING;

DELETE FROM role_permissions
WHERE permission IN ('INVENTORY_VIEW', 'INVENTORY_MANAGE');

INSERT INTO role_permissions (role_id, permission)
SELECT id, permission
FROM roles
CROSS JOIN (VALUES ('CARDS_VIEW'), ('COLLECTION_VIEW'), ('COLLECTION_MANAGE'), ('ROLE_MANAGE'), ('ACCOUNT_MANAGE')) AS admin_permissions(permission)
WHERE lower(name) = 'admin'
ON CONFLICT DO NOTHING;

INSERT INTO role_permissions (role_id, permission)
SELECT id, permission
FROM roles
CROSS JOIN (VALUES ('CARDS_VIEW'), ('COLLECTION_VIEW'), ('COLLECTION_MANAGE')) AS user_permissions(permission)
WHERE lower(name) = 'user'
ON CONFLICT DO NOTHING;

INSERT INTO account_roles (account_id, role_id)
SELECT accounts.id, roles.id
FROM accounts
JOIN roles ON lower(roles.name) = 'user'
WHERE NOT EXISTS (
    SELECT 1 FROM account_roles WHERE account_roles.account_id = accounts.id
)
ON CONFLICT DO NOTHING;

INSERT INTO collections (id, account_id, name)
SELECT gen_random_uuid()::VARCHAR, account.id, 'My Collection'
FROM accounts account
WHERE NOT EXISTS (SELECT 1 FROM collections WHERE collections.account_id = account.id);

ALTER TABLE owned_cards ADD COLUMN collection_id VARCHAR(36);
UPDATE owned_cards card
SET collection_id = collection.id
FROM collections collection
WHERE collection.account_id = card.account_id;
ALTER TABLE owned_cards ALTER COLUMN collection_id SET NOT NULL;
ALTER TABLE owned_cards DROP CONSTRAINT uk_owned_cards_account_printing_finish;
ALTER TABLE owned_cards ADD CONSTRAINT fk_collection_cards_collection
    FOREIGN KEY (collection_id) REFERENCES collections (id) ON DELETE CASCADE;
ALTER TABLE owned_cards ADD CONSTRAINT uk_collection_cards_printing_finish
    UNIQUE (collection_id, scryfall_id, finish);
ALTER TABLE owned_cards DROP COLUMN account_id;
ALTER TABLE owned_cards RENAME TO collection_cards;

ALTER TABLE collection_snapshots ADD COLUMN collection_id VARCHAR(36);
UPDATE collection_snapshots snapshot
SET collection_id = collection.id
FROM collections collection
WHERE collection.account_id = snapshot.account_id;
ALTER TABLE collection_snapshots ALTER COLUMN collection_id SET NOT NULL;
ALTER TABLE collection_snapshots DROP CONSTRAINT uk_collection_snapshots_account_date;
ALTER TABLE collection_snapshots ADD CONSTRAINT fk_collection_snapshots_collection
    FOREIGN KEY (collection_id) REFERENCES collections (id) ON DELETE CASCADE;
ALTER TABLE collection_snapshots ADD CONSTRAINT uk_collection_snapshots_collection_date
    UNIQUE (collection_id, snapshot_date);
ALTER TABLE collection_snapshots DROP COLUMN account_id;

CREATE INDEX idx_collection_cards_collection_id ON collection_cards (collection_id);
CREATE INDEX idx_collection_snapshots_collection_date ON collection_snapshots (collection_id, snapshot_date DESC);
