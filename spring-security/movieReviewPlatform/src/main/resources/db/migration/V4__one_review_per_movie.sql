-- Keep the newest review for each (movie, user) pair before enforcing uniqueness.
DELETE FROM reviews AS review
USING (
  SELECT id,
         ROW_NUMBER() OVER (
           PARTITION BY movie_id, user_id
           ORDER BY created_at DESC, id DESC
         ) AS rn
  FROM reviews
) AS ranked
WHERE review.id = ranked.id
  AND ranked.rn > 1;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'uq_reviews_movie_user'
      AND conrelid = 'reviews'::regclass
  ) THEN
    ALTER TABLE reviews
      ADD CONSTRAINT uq_reviews_movie_user UNIQUE (movie_id, user_id);
  END IF;
END $$;
