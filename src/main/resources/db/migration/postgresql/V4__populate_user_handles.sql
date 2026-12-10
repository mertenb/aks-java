UPDATE "user"
SET user_handle = gen_random_uuid()
WHERE user_handle IS NULL;

ALTER TABLE "user" ALTER COLUMN user_handle SET NOT NULL;
