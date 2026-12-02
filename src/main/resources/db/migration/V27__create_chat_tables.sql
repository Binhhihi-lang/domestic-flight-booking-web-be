-- =====================================================================
-- V27__create_chat_tables.sql
-- Hệ thống Chat Realtime hỗ trợ khách hàng (WebSocket + STOMP)
--   1. Bảng chat_conversations (hỗ trợ Hybrid Auto-Routing + Atomic Assign)
--   2. Bảng chat_messages (TEXT, IMAGE, BOOKING_CARD, SYSTEM_NOTICE)
--   3. Seed 4 quyền RBAC module CHAT cho CUSTOMER, STAFF, ADMIN
-- =====================================================================

CREATE TABLE chat_conversations (
    id                      BIGSERIAL       PRIMARY KEY,
    customer_id             BIGINT          NOT NULL REFERENCES users(id),
    assigned_staff_id       BIGINT          NULL REFERENCES users(id),
    booking_id              BIGINT          NULL REFERENCES bookings(id),
    status                  VARCHAR(20)     NOT NULL DEFAULT 'WAITING',
    last_message_preview    VARCHAR(255)    NULL,
    last_message_at         TIMESTAMPTZ     NULL,
    unread_customer_count   INT             NOT NULL DEFAULT 0,
    unread_staff_count      INT             NOT NULL DEFAULT 0,
    assigned_at             TIMESTAMPTZ     NULL,
    closed_at               TIMESTAMPTZ     NULL,
    closed_by               BIGINT          NULL REFERENCES users(id),
    version                 BIGINT          NOT NULL DEFAULT 0,
    is_deleted              BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_chat_conv_status CHECK (status IN ('WAITING', 'OPEN', 'CLOSED'))
);

CREATE INDEX idx_chat_conv_customer_status
    ON chat_conversations (customer_id, status)
    WHERE is_deleted = FALSE;

CREATE INDEX idx_chat_conv_queue
    ON chat_conversations (status, last_message_at DESC)
    WHERE is_deleted = FALSE;

CREATE INDEX idx_chat_conv_staff
    ON chat_conversations (assigned_staff_id, status, last_message_at DESC)
    WHERE is_deleted = FALSE;

-- Mỗi khách hàng chỉ có tối đa 1 hội thoại đang hoạt động (WAITING hoặc OPEN) tại một thời điểm
CREATE UNIQUE INDEX uq_chat_conv_one_active_per_customer
    ON chat_conversations (customer_id)
    WHERE status IN ('WAITING', 'OPEN') AND is_deleted = FALSE;

CREATE TABLE chat_messages (
    id                  BIGSERIAL       PRIMARY KEY,
    conversation_id     BIGINT          NOT NULL REFERENCES chat_conversations(id),
    sender_id           BIGINT          NULL REFERENCES users(id),
    sender_role         VARCHAR(20)     NOT NULL,
    message_type        VARCHAR(20)     NOT NULL DEFAULT 'TEXT',
    content             TEXT            NOT NULL DEFAULT '',
    attachment_url      VARCHAR(500)    NULL,
    booking_id          BIGINT          NULL REFERENCES bookings(id),
    is_read             BOOLEAN         NOT NULL DEFAULT FALSE,
    read_at             TIMESTAMPTZ     NULL,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_chat_msg_sender_role CHECK (sender_role IN ('CUSTOMER', 'STAFF', 'ADMIN', 'SYSTEM')),
    CONSTRAINT chk_chat_msg_type CHECK (message_type IN ('TEXT', 'IMAGE', 'BOOKING_CARD', 'SYSTEM_NOTICE'))
);

CREATE INDEX idx_chat_msg_conv_id_desc
    ON chat_messages (conversation_id, id DESC)
    WHERE is_deleted = FALSE;

-- =====================================================================
-- Seed RBAC Permissions cho module CHAT
-- =====================================================================
INSERT INTO permissions (permission_key, description, module) VALUES
    ('CHAT_SELF',             'Khách hàng tạo hội thoại, nhắn tin và xem lịch sử chat của chính mình', 'CHAT'),
    ('CHAT_SUPPORT_READ',     'Xem hàng chờ và danh sách hội thoại hỗ trợ khách hàng',                 'CHAT'),
    ('CHAT_SUPPORT_REPLY',    'Tiếp nhận, trả lời, trả về hàng chờ và đóng hội thoại hỗ trợ',          'CHAT'),
    ('CHAT_SUPPORT_REASSIGN', 'Chuyển giao hội thoại hỗ trợ sang nhân viên khác',                      'CHAT')
ON CONFLICT (permission_key) DO NOTHING;

-- CUSTOMER: CHAT_SELF
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.permission_key IN ('CHAT_SELF')
WHERE r.name = 'CUSTOMER'
ON CONFLICT DO NOTHING;

-- STAFF: CHAT_SUPPORT_READ, CHAT_SUPPORT_REPLY
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.permission_key IN ('CHAT_SUPPORT_READ', 'CHAT_SUPPORT_REPLY')
WHERE r.name = 'STAFF'
ON CONFLICT DO NOTHING;

-- ADMIN: CHAT_SUPPORT_READ, CHAT_SUPPORT_REPLY, CHAT_SUPPORT_REASSIGN
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.permission_key IN ('CHAT_SUPPORT_READ', 'CHAT_SUPPORT_REPLY', 'CHAT_SUPPORT_REASSIGN')
WHERE r.name = 'ADMIN'
ON CONFLICT DO NOTHING;
