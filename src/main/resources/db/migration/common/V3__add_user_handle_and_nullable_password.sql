ALTER TABLE "user" ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE "user" ADD COLUMN user_handle UUID;
CREATE UNIQUE INDEX uq_user_user_handle ON "user" (user_handle);
