ALTER TABLE chat_messages
    ADD COLUMN reply_to_message_id BIGINT NULL
        REFERENCES chat_messages(id);

CREATE INDEX idx_chat_msg_reply_to
    ON chat_messages (reply_to_message_id)
    WHERE reply_to_message_id IS NOT NULL;
