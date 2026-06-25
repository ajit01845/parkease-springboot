-- Fix notification read_at column to allow NULL values
-- This resolves the constraint violation that was causing booking transaction rollbacks
-- Reference: NotificationService.java line 50

ALTER TABLE notifications MODIFY COLUMN read_at DATETIME NULL;
