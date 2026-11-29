-- Remove only empty legacy placeholders created automatically by older application code.
-- Collections containing cards are preserved, even if they use the old default name.
DELETE FROM collections collection
WHERE lower(collection.name) = 'my collection'
  AND NOT EXISTS (
      SELECT 1
      FROM collection_cards card
      WHERE card.collection_id = collection.id
  );
