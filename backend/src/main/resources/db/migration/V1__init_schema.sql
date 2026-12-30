-- =====================================================================
-- GlowDesk 美业云管家 SaaS 多租户管理系统 - 初始化表结构
-- 规范：共享库 + 共享 Schema + tenant_id 数据隔离
-- 模块前缀：sys_ 系统 / ten_ 租户 / iam_ 认证 / crm_ 客户 / app_ 预约
--          sch_ 排班 / svc_ 服务 / mem_ 会员 / ord_ 订单 / pay_ 支付
--          mkt_ 营销 / emp_ 员工 / fin_ 财务 / inv_ 库存 / rpt_ 报表 / ai_ AI
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------
-- 租户与套餐
-- ---------------------------------------------------------------------
CREATE TABLE ten_plan (
    id                BIGSERIAL PRIMARY KEY,
    plan_code         VARCHAR(32)  NOT NULL UNIQUE,
    plan_name         VARCHAR(64)  NOT NULL,
    description       TEXT,
    price_monthly     NUMERIC(12,2) NOT NULL DEFAULT 0,
    price_yearly      NUMERIC(12,2) NOT NULL DEFAULT 0,
    max_stores        INT NOT NULL DEFAULT 1,
    max_employees     INT NOT NULL DEFAULT 10,
    features          JSONB NOT NULL DEFAULT '[]'::jsonb,
    trial_days        INT NOT NULL DEFAULT 0,
    status            SMALLINT NOT NULL DEFAULT 1,
    sort_order        INT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE ten_tenant (
    id                BIGSERIAL PRIMARY KEY,
    tenant_code       VARCHAR(32)  NOT NULL,
    name              VARCHAR(100) NOT NULL,
    industry          VARCHAR(50),
    contact_name      VARCHAR(50),
    contact_phone     VARCHAR(20),
    plan_id           BIGINT REFERENCES ten_plan(id),
    plan_expire_at    TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    max_stores        INT NOT NULL DEFAULT 1,
    max_employees     INT NOT NULL DEFAULT 10,
    features          JSONB NOT NULL DEFAULT '[]'::jsonb,
    reject_reason     VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_ten_tenant_code ON ten_tenant (tenant_code) WHERE deleted = FALSE;

CREATE TABLE ten_subscription (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL REFERENCES ten_tenant(id),
    plan_id           BIGINT REFERENCES ten_plan(id),
    action            VARCHAR(20) NOT NULL,
    months            INT NOT NULL DEFAULT 1,
    amount            NUMERIC(12,2) NOT NULL DEFAULT 0,
    start_at          TIMESTAMPTZ,
    end_at            TIMESTAMPTZ,
    operator_id       BIGINT,
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ten_subscription_tenant ON ten_subscription (tenant_id, created_at DESC);

CREATE TABLE ten_store (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_code        VARCHAR(32) NOT NULL,
    name              VARCHAR(100) NOT NULL,
    is_headquarter    BOOLEAN NOT NULL DEFAULT FALSE,
    phone             VARCHAR(30),
    address           VARCHAR(255),
    manager_id        BIGINT,
    business_status   VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    open_time         TIME NOT NULL DEFAULT '09:00',
    close_time        TIME NOT NULL DEFAULT '21:00',
    description       VARCHAR(500),
    image_url         VARCHAR(255),
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_ten_store_code ON ten_store (tenant_id, store_code) WHERE deleted = FALSE;
CREATE INDEX idx_ten_store_tenant ON ten_store (tenant_id) WHERE deleted = FALSE;

-- ---------------------------------------------------------------------
-- 系统管理
-- ---------------------------------------------------------------------
CREATE TABLE sys_user (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT,
    username          VARCHAR(50)  NOT NULL,
    password          VARCHAR(100) NOT NULL,
    nickname          VARCHAR(50),
    phone             VARCHAR(20),
    email             VARCHAR(100),
    avatar            VARCHAR(255),
    gender            VARCHAR(10),
    user_type         VARCHAR(20) NOT NULL DEFAULT 'TENANT',
    employee_id       BIGINT,
    status            SMALLINT NOT NULL DEFAULT 1,
    last_login_at     TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_sys_user_username ON sys_user (username) WHERE deleted = FALSE;
CREATE INDEX idx_sys_user_tenant ON sys_user (tenant_id) WHERE deleted = FALSE;

CREATE TABLE sys_role (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT,
    role_code         VARCHAR(50) NOT NULL,
    role_name         VARCHAR(50) NOT NULL,
    description       VARCHAR(255),
    data_scope        VARCHAR(20) NOT NULL DEFAULT 'ALL',
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_sys_role_code ON sys_role (COALESCE(tenant_id, 0), role_code) WHERE deleted = FALSE;

CREATE TABLE sys_menu (
    id                BIGSERIAL PRIMARY KEY,
    parent_id         BIGINT NOT NULL DEFAULT 0,
    menu_name         VARCHAR(50) NOT NULL,
    menu_type         VARCHAR(10) NOT NULL DEFAULT 'MENU',
    path              VARCHAR(150),
    component         VARCHAR(150),
    perms             VARCHAR(100),
    icon              VARCHAR(50),
    sort_order        INT NOT NULL DEFAULT 0,
    visible           BOOLEAN NOT NULL DEFAULT TRUE,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_menu_parent ON sys_menu (parent_id);

CREATE TABLE sys_role_menu (
    id                BIGSERIAL PRIMARY KEY,
    role_id           BIGINT NOT NULL,
    menu_id           BIGINT NOT NULL,
    UNIQUE (role_id, menu_id)
);

CREATE TABLE sys_user_role (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT NOT NULL,
    role_id           BIGINT NOT NULL,
    UNIQUE (user_id, role_id)
);

CREATE TABLE sys_user_store (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    user_id           BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    UNIQUE (user_id, store_id)
);

CREATE TABLE sys_dept (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    parent_id         BIGINT NOT NULL DEFAULT 0,
    dept_name         VARCHAR(64) NOT NULL,
    leader            VARCHAR(50),
    phone             VARCHAR(20),
    sort_order        INT NOT NULL DEFAULT 0,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_sys_dept_tenant ON sys_dept (tenant_id);

CREATE TABLE sys_post (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    post_code         VARCHAR(32) NOT NULL,
    post_name         VARCHAR(50) NOT NULL,
    sort_order        INT NOT NULL DEFAULT 0,
    status            SMALLINT NOT NULL DEFAULT 1,
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_sys_post_code ON sys_post (tenant_id, post_code) WHERE deleted = FALSE;

CREATE TABLE sys_user_post (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT NOT NULL,
    post_id           BIGINT NOT NULL,
    UNIQUE (user_id, post_id)
);

CREATE TABLE sys_dict_type (
    id                BIGSERIAL PRIMARY KEY,
    dict_name         VARCHAR(64) NOT NULL,
    dict_type         VARCHAR(64) NOT NULL UNIQUE,
    status            SMALLINT NOT NULL DEFAULT 1,
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE sys_dict_data (
    id                BIGSERIAL PRIMARY KEY,
    dict_type         VARCHAR(64) NOT NULL,
    dict_label        VARCHAR(64) NOT NULL,
    dict_value        VARCHAR(64) NOT NULL,
    sort_order        INT NOT NULL DEFAULT 0,
    tag_type          VARCHAR(20),
    status            SMALLINT NOT NULL DEFAULT 1,
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_dict_data_type ON sys_dict_data (dict_type);

CREATE TABLE sys_config (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    config_key        VARCHAR(100) NOT NULL,
    config_value      VARCHAR(500) NOT NULL,
    config_name       VARCHAR(100),
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, config_key)
);

CREATE TABLE sys_file (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    file_name         VARCHAR(120) NOT NULL,
    original_name     VARCHAR(255) NOT NULL,
    file_path         VARCHAR(255) NOT NULL,
    file_url          VARCHAR(255) NOT NULL,
    file_size         BIGINT NOT NULL DEFAULT 0,
    content_type      VARCHAR(100),
    biz_type          VARCHAR(50),
    uploader_id       BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_file_tenant ON sys_file (tenant_id, created_at DESC);

CREATE TABLE sys_login_log (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT,
    user_id           BIGINT,
    username          VARCHAR(50),
    user_type         VARCHAR(20),
    ip                VARCHAR(64),
    user_agent        VARCHAR(255),
    status            VARCHAR(10) NOT NULL,
    message           VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_login_log_tenant ON sys_login_log (tenant_id, created_at DESC);

CREATE TABLE sys_oper_log (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT,
    user_id           BIGINT,
    username          VARCHAR(50),
    module            VARCHAR(50),
    operation         VARCHAR(80),
    method            VARCHAR(150),
    request_uri       VARCHAR(255),
    request_method    VARCHAR(10),
    request_params    TEXT,
    ip                VARCHAR(64),
    status            VARCHAR(10) NOT NULL DEFAULT 'SUCCESS',
    error_msg         VARCHAR(500),
    cost_ms           BIGINT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_oper_log_tenant ON sys_oper_log (tenant_id, created_at DESC);

CREATE TABLE sys_notification (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    user_id           BIGINT,
    title             VARCHAR(120) NOT NULL,
    content           VARCHAR(500),
    type              VARCHAR(30) NOT NULL DEFAULT 'SYSTEM',
    link              VARCHAR(255),
    read_flag         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_notification_tenant ON sys_notification (tenant_id, read_flag, created_at DESC);

-- ---------------------------------------------------------------------
-- 会员等级（客户表引用）
-- ---------------------------------------------------------------------
CREATE TABLE mem_level (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    level_name        VARCHAR(50) NOT NULL,
    rank              INT NOT NULL DEFAULT 1,
    discount          NUMERIC(5,2) NOT NULL DEFAULT 100.00,
    points_rate       NUMERIC(5,2) NOT NULL DEFAULT 1.00,
    upgrade_threshold NUMERIC(14,2) NOT NULL DEFAULT 0,
    color             VARCHAR(20) DEFAULT '#7c6cf0',
    benefits          VARCHAR(500),
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, level_name)
);

-- ---------------------------------------------------------------------
-- 客户 CRM
-- ---------------------------------------------------------------------
CREATE TABLE crm_customer (
    id                    BIGSERIAL PRIMARY KEY,
    tenant_id             BIGINT NOT NULL,
    store_id              BIGINT,
    customer_no           VARCHAR(32) NOT NULL,
    name                  VARCHAR(50) NOT NULL,
    phone                 VARCHAR(20) NOT NULL,
    gender                VARCHAR(10) DEFAULT 'UNKNOWN',
    birthday              DATE,
    source                VARCHAR(30) DEFAULT 'WALK_IN',
    advisor_id            BIGINT,
    level_id              BIGINT REFERENCES mem_level(id),
    remark                VARCHAR(500),
    status                SMALLINT NOT NULL DEFAULT 1,
    register_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_consume_at       TIMESTAMPTZ,
    total_consume_amount  NUMERIC(14,2) NOT NULL DEFAULT 0,
    total_consume_count   INT NOT NULL DEFAULT 0,
    points                INT NOT NULL DEFAULT 0 CHECK (points >= 0),
    balance               NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted               BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_crm_customer_no ON crm_customer (tenant_id, customer_no) WHERE deleted = FALSE;
CREATE UNIQUE INDEX uk_crm_customer_phone ON crm_customer (tenant_id, phone) WHERE deleted = FALSE;
CREATE INDEX idx_crm_customer_store ON crm_customer (tenant_id, store_id) WHERE deleted = FALSE;
CREATE INDEX idx_crm_customer_advisor ON crm_customer (tenant_id, advisor_id);
CREATE INDEX idx_crm_customer_last_consume ON crm_customer (tenant_id, last_consume_at);

CREATE TABLE crm_customer_tag (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    tag_name          VARCHAR(32) NOT NULL,
    color             VARCHAR(20) DEFAULT '#7c6cf0',
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, tag_name)
);

CREATE TABLE crm_customer_tag_rel (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    tag_id            BIGINT NOT NULL REFERENCES crm_customer_tag(id),
    UNIQUE (customer_id, tag_id)
);

CREATE TABLE crm_follow_up (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    employee_id       BIGINT,
    follow_type       VARCHAR(20) NOT NULL DEFAULT 'PHONE',
    content           TEXT NOT NULL,
    result            VARCHAR(30),
    next_follow_at    TIMESTAMPTZ,
    task_id           BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_crm_follow_up_customer ON crm_follow_up (tenant_id, customer_id, created_at DESC);

CREATE TABLE crm_visit_task (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    task_type         VARCHAR(30) NOT NULL,
    due_date          DATE NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    assignee_id       BIGINT,
    order_id          BIGINT,
    card_id           BIGINT,
    completed_at      TIMESTAMPTZ,
    result            VARCHAR(255),
    follow_up_id      BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_crm_visit_task_tenant ON crm_visit_task (tenant_id, status, due_date);
CREATE INDEX idx_crm_visit_task_customer ON crm_visit_task (tenant_id, customer_id);

-- ---------------------------------------------------------------------
-- 服务项目
-- ---------------------------------------------------------------------
CREATE TABLE svc_category (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    name              VARCHAR(50) NOT NULL,
    sort_order        INT NOT NULL DEFAULT 0,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_svc_category_tenant ON svc_category (tenant_id);

CREATE TABLE svc_service (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    category_id       BIGINT REFERENCES svc_category(id),
    name              VARCHAR(100) NOT NULL,
    image_url         VARCHAR(255),
    duration_minutes  INT NOT NULL DEFAULT 60,
    standard_price    NUMERIC(12,2) NOT NULL DEFAULT 0,
    member_price      NUMERIC(12,2) NOT NULL DEFAULT 0,
    description       TEXT,
    sort_order        INT NOT NULL DEFAULT 0,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_svc_service_tenant ON svc_service (tenant_id, category_id);

CREATE TABLE svc_store_price (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    service_id        BIGINT NOT NULL REFERENCES svc_service(id),
    standard_price    NUMERIC(12,2) NOT NULL,
    member_price      NUMERIC(12,2) NOT NULL,
    enabled           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, store_id, service_id)
);

-- ---------------------------------------------------------------------
-- 员工 / 提成规则 / 排班
-- ---------------------------------------------------------------------
CREATE TABLE emp_employee (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    employee_no       VARCHAR(32) NOT NULL,
    name              VARCHAR(50) NOT NULL,
    gender            VARCHAR(10) DEFAULT 'UNKNOWN',
    phone             VARCHAR(20),
    position          VARCHAR(50),
    level             VARCHAR(30),
    avatar            VARCHAR(255),
    base_salary       NUMERIC(12,2) NOT NULL DEFAULT 0,
    hire_date         DATE,
    status            SMALLINT NOT NULL DEFAULT 1,
    remark            VARCHAR(500),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_emp_employee_no ON emp_employee (tenant_id, employee_no) WHERE deleted = FALSE;
CREATE INDEX idx_emp_employee_store ON emp_employee (tenant_id, store_id) WHERE deleted = FALSE;

CREATE TABLE emp_service (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    employee_id       BIGINT NOT NULL REFERENCES emp_employee(id),
    service_id        BIGINT NOT NULL REFERENCES svc_service(id),
    UNIQUE (tenant_id, employee_id, service_id)
);

CREATE TABLE emp_commission_rule (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    rule_name         VARCHAR(100) NOT NULL,
    rule_type         VARCHAR(30) NOT NULL,
    target_type       VARCHAR(20) NOT NULL DEFAULT 'ALL',
    target_id         BIGINT,
    employee_id       BIGINT,
    rate              NUMERIC(8,4) NOT NULL DEFAULT 0,
    fixed_amount      NUMERIC(12,2) NOT NULL DEFAULT 0,
    tiers             JSONB,
    priority          INT NOT NULL DEFAULT 100,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_emp_commission_rule_tenant ON emp_commission_rule (tenant_id, status);

CREATE TABLE sch_schedule (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    employee_id       BIGINT NOT NULL REFERENCES emp_employee(id),
    work_date         DATE NOT NULL,
    start_time        TIME NOT NULL DEFAULT '10:00',
    end_time          TIME NOT NULL DEFAULT '19:00',
    shift_type        VARCHAR(20) NOT NULL DEFAULT 'FULL',
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, employee_id, work_date)
);
CREATE INDEX idx_sch_schedule_store ON sch_schedule (tenant_id, store_id, work_date);

CREATE TABLE sch_leave (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    employee_id       BIGINT NOT NULL REFERENCES emp_employee(id),
    leave_type        VARCHAR(20) NOT NULL DEFAULT 'PERSONAL',
    start_date        DATE NOT NULL,
    end_date          DATE NOT NULL,
    reason            VARCHAR(255),
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    approver_id       BIGINT,
    approver_remark   VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sch_leave_tenant ON sch_leave (tenant_id, status);

CREATE TABLE sch_attendance (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    employee_id       BIGINT NOT NULL REFERENCES emp_employee(id),
    work_date         DATE NOT NULL,
    check_in          TIMESTAMPTZ,
    check_out         TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, employee_id, work_date)
);

CREATE TABLE sch_shift_change (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           BIGINT NOT NULL,
    store_id            BIGINT,
    employee_id         BIGINT NOT NULL REFERENCES emp_employee(id),
    original_date       DATE NOT NULL,
    target_date         DATE NOT NULL,
    original_start_time TIME,
    original_end_time   TIME,
    target_start_time   TIME,
    target_end_time     TIME,
    reason              VARCHAR(255),
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    approver_id         BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 预约（数据库级防冲突：排他约束）
-- ---------------------------------------------------------------------
CREATE TABLE app_appointment (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    appointment_no    VARCHAR(32) NOT NULL,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    service_id        BIGINT NOT NULL REFERENCES svc_service(id),
    employee_id       BIGINT NOT NULL REFERENCES emp_employee(id),
    appoint_date      DATE NOT NULL,
    start_time        TIME NOT NULL,
    end_time          TIME NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    source            VARCHAR(20) NOT NULL DEFAULT 'STORE',
    remark            VARCHAR(500),
    cancel_reason     VARCHAR(255),
    order_id          BIGINT,
    created_by        BIGINT,
    confirmed_at      TIMESTAMPTZ,
    arrived_at        TIMESTAMPTZ,
    started_at        TIMESTAMPTZ,
    completed_at      TIMESTAMPTZ,
    cancelled_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE,
    time_range        tsrange GENERATED ALWAYS AS (tsrange(appoint_date + start_time, appoint_date + end_time, '[)')) STORED,
    CONSTRAINT chk_app_time CHECK (end_time > start_time)
);
CREATE UNIQUE INDEX uk_app_appointment_no ON app_appointment (tenant_id, appointment_no);
CREATE INDEX idx_app_appointment_date ON app_appointment (tenant_id, store_id, appoint_date);
CREATE INDEX idx_app_appointment_employee ON app_appointment (tenant_id, employee_id, appoint_date);
CREATE INDEX idx_app_appointment_customer ON app_appointment (tenant_id, customer_id);
ALTER TABLE app_appointment
    ADD CONSTRAINT ex_app_appointment_employee_no_overlap
    EXCLUDE USING gist (employee_id WITH =, time_range WITH &&)
    WHERE (deleted = FALSE AND status IN ('PENDING', 'CONFIRMED', 'ARRIVED', 'IN_SERVICE'));

-- ---------------------------------------------------------------------
-- 会员卡 / 储值 / 次卡 / 套餐 / 积分
-- ---------------------------------------------------------------------
CREATE TABLE mem_card (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    store_id          BIGINT,
    card_no           VARCHAR(32) NOT NULL UNIQUE,
    card_type         VARCHAR(20) NOT NULL,
    card_name         VARCHAR(80) NOT NULL,
    balance           NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
    gift_balance      NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (gift_balance >= 0),
    principal_balance NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (principal_balance >= 0),
    total_recharge    NUMERIC(14,2) NOT NULL DEFAULT 0,
    total_gift        NUMERIC(14,2) NOT NULL DEFAULT 0,
    remaining_times   INT,
    total_times       INT,
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    expire_at         TIMESTAMPTZ,
    opened_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_mem_card_customer ON mem_card (tenant_id, customer_id);
CREATE INDEX idx_mem_card_type ON mem_card (tenant_id, card_type, status);

CREATE TABLE mem_card_item (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    card_id           BIGINT NOT NULL REFERENCES mem_card(id),
    service_id        BIGINT NOT NULL,
    service_name      VARCHAR(100) NOT NULL,
    total_times       INT NOT NULL DEFAULT 0,
    used_times        INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_mem_card_item_card ON mem_card_item (tenant_id, card_id);

CREATE TABLE mem_card_transaction (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    card_id           BIGINT NOT NULL REFERENCES mem_card(id),
    customer_id       BIGINT NOT NULL,
    store_id          BIGINT,
    tx_no             VARCHAR(40) NOT NULL UNIQUE,
    tx_type           VARCHAR(30) NOT NULL,
    amount            NUMERIC(14,2) NOT NULL DEFAULT 0,
    gift_amount       NUMERIC(14,2) NOT NULL DEFAULT 0,
    balance_before    NUMERIC(14,2) NOT NULL DEFAULT 0,
    balance_after     NUMERIC(14,2) NOT NULL DEFAULT 0,
    gift_before       NUMERIC(14,2) NOT NULL DEFAULT 0,
    gift_after        NUMERIC(14,2) NOT NULL DEFAULT 0,
    times_change      INT NOT NULL DEFAULT 0,
    times_before      INT,
    times_after       INT,
    order_id          BIGINT,
    related_tx_id     BIGINT,
    operator_id       BIGINT,
    idempotent_key    VARCHAR(100) UNIQUE,
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_mem_card_tx_card ON mem_card_transaction (tenant_id, card_id, created_at DESC);
CREATE INDEX idx_mem_card_tx_customer ON mem_card_transaction (tenant_id, customer_id, created_at DESC);

CREATE TABLE mem_points_log (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    change_amount     INT NOT NULL,
    before_points     INT NOT NULL,
    after_points      INT NOT NULL,
    biz_type          VARCHAR(30) NOT NULL,
    order_id          BIGINT,
    operator_id       BIGINT,
    remark            VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_mem_points_log_customer ON mem_points_log (tenant_id, customer_id, created_at DESC);

-- ---------------------------------------------------------------------
-- 订单 / 支付 / 退款
-- ---------------------------------------------------------------------
CREATE TABLE ord_order (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              BIGINT NOT NULL,
    store_id               BIGINT NOT NULL,
    order_no               VARCHAR(40) NOT NULL UNIQUE,
    customer_id            BIGINT NOT NULL REFERENCES crm_customer(id),
    customer_name          VARCHAR(60),
    cashier_id             BIGINT,
    appointment_id         BIGINT,
    coupon_user_id         BIGINT,
    total_amount           NUMERIC(14,2) NOT NULL DEFAULT 0,
    discount_amount        NUMERIC(14,2) NOT NULL DEFAULT 0,
    member_discount_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
    coupon_amount          NUMERIC(14,2) NOT NULL DEFAULT 0,
    points_used            INT NOT NULL DEFAULT 0,
    points_deduct_amount   NUMERIC(14,2) NOT NULL DEFAULT 0,
    receivable_amount      NUMERIC(14,2) NOT NULL DEFAULT 0,
    paid_amount            NUMERIC(14,2) NOT NULL DEFAULT 0,
    refunded_amount        NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (refunded_amount >= 0),
    status                 VARCHAR(20) NOT NULL DEFAULT 'HOLD',
    remark                 VARCHAR(500),
    price_adjust_reason    VARCHAR(255),
    price_adjusted_by      BIGINT,
    paid_at                TIMESTAMPTZ,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ord_order_tenant ON ord_order (tenant_id, store_id, created_at DESC);
CREATE INDEX idx_ord_order_customer ON ord_order (tenant_id, customer_id, created_at DESC);
CREATE INDEX idx_ord_order_status ON ord_order (tenant_id, status);

CREATE TABLE ord_order_item (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    order_id          BIGINT NOT NULL REFERENCES ord_order(id),
    item_type         VARCHAR(10) NOT NULL,
    item_id           BIGINT NOT NULL,
    item_name         VARCHAR(120) NOT NULL,
    price             NUMERIC(12,2) NOT NULL DEFAULT 0,
    quantity          INT NOT NULL DEFAULT 1,
    amount            NUMERIC(14,2) NOT NULL DEFAULT 0,
    discount_amount   NUMERIC(14,2) NOT NULL DEFAULT 0,
    actual_amount     NUMERIC(14,2) NOT NULL DEFAULT 0,
    refunded_amount   NUMERIC(14,2) NOT NULL DEFAULT 0,
    refunded_quantity INT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ord_order_item_order ON ord_order_item (tenant_id, order_id);

CREATE TABLE ord_order_item_staff (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    order_item_id     BIGINT NOT NULL REFERENCES ord_order_item(id),
    employee_id       BIGINT NOT NULL,
    employee_name     VARCHAR(50),
    share_ratio       NUMERIC(6,4) NOT NULL DEFAULT 1,
    actual_amount     NUMERIC(14,2) NOT NULL DEFAULT 0
);
CREATE INDEX idx_ord_item_staff_item ON ord_order_item_staff (tenant_id, order_item_id);

CREATE TABLE pay_transaction (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    order_id          BIGINT NOT NULL REFERENCES ord_order(id),
    pay_no            VARCHAR(40) NOT NULL UNIQUE,
    transaction_no    VARCHAR(64) NOT NULL UNIQUE,
    direction         VARCHAR(10) NOT NULL DEFAULT 'PAY',
    channel           VARCHAR(20) NOT NULL,
    amount            NUMERIC(14,2) NOT NULL DEFAULT 0,
    status            VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    card_id           BIGINT,
    related_tx_id     BIGINT,
    refund_id         BIGINT,
    idempotent_key    VARCHAR(100) UNIQUE,
    channel_trade_no  VARCHAR(80),
    remark            VARCHAR(255),
    paid_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_pay_tx_order ON pay_transaction (tenant_id, order_id);
CREATE INDEX idx_pay_tx_created ON pay_transaction (tenant_id, store_id, created_at DESC);

CREATE TABLE pay_transaction_item (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    transaction_id    BIGINT NOT NULL REFERENCES pay_transaction(id),
    order_item_id     BIGINT NOT NULL,
    quantity          INT NOT NULL DEFAULT 1,
    amount            NUMERIC(14,2) NOT NULL DEFAULT 0
);

CREATE TABLE pay_refund (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    order_id          BIGINT NOT NULL REFERENCES ord_order(id),
    refund_no         VARCHAR(40) NOT NULL UNIQUE,
    amount            NUMERIC(14,2) NOT NULL,
    refund_type       VARCHAR(20) NOT NULL DEFAULT 'PARTIAL',
    reason            VARCHAR(255),
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    applied_by        BIGINT,
    audited_by        BIGINT,
    audit_remark      VARCHAR(255),
    audited_at        TIMESTAMPTZ,
    processed_at      TIMESTAMPTZ,
    idempotent_key    VARCHAR(100) UNIQUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_pay_refund_order ON pay_refund (tenant_id, order_id);
CREATE INDEX idx_pay_refund_status ON pay_refund (tenant_id, status);

CREATE TABLE pay_refund_leg (
    id                    BIGSERIAL PRIMARY KEY,
    tenant_id             BIGINT NOT NULL,
    refund_id             BIGINT NOT NULL REFERENCES pay_refund(id),
    original_transaction_id BIGINT NOT NULL,
    refund_transaction_id BIGINT NOT NULL,
    channel               VARCHAR(20) NOT NULL,
    amount                NUMERIC(14,2) NOT NULL DEFAULT 0,
    card_id               BIGINT,
    restored_points       INT NOT NULL DEFAULT 0,
    remark                VARCHAR(255),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_pay_refund_leg_refund ON pay_refund_leg (tenant_id, refund_id);

-- ---------------------------------------------------------------------
-- 营销
-- ---------------------------------------------------------------------
CREATE TABLE mkt_coupon (
    id                    BIGSERIAL PRIMARY KEY,
    tenant_id             BIGINT NOT NULL,
    name                  VARCHAR(100) NOT NULL,
    coupon_type           VARCHAR(20) NOT NULL,
    threshold_amount      NUMERIC(12,2) NOT NULL DEFAULT 0,
    reduce_amount         NUMERIC(12,2) NOT NULL DEFAULT 0,
    discount_rate         NUMERIC(5,2) NOT NULL DEFAULT 100,
    max_discount          NUMERIC(12,2),
    scope                 VARCHAR(20) NOT NULL DEFAULT 'ALL',
    scope_ids             JSONB,
    total_count           INT NOT NULL DEFAULT 0,
    issued_count          INT NOT NULL DEFAULT 0,
    used_count            INT NOT NULL DEFAULT 0,
    per_user_limit        INT NOT NULL DEFAULT 1,
    valid_from            TIMESTAMPTZ NOT NULL,
    valid_to              TIMESTAMPTZ NOT NULL,
    applicable_stores     JSONB,
    applicable_customer   VARCHAR(20) NOT NULL DEFAULT 'ALL',
    stackable             BOOLEAN NOT NULL DEFAULT FALSE,
    status                SMALLINT NOT NULL DEFAULT 1,
    description           VARCHAR(500),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted               BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE mkt_coupon_user (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    coupon_id         BIGINT NOT NULL REFERENCES mkt_coupon(id),
    coupon_code       VARCHAR(32) NOT NULL UNIQUE,
    status            VARCHAR(20) NOT NULL DEFAULT 'UNUSED',
    received_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    expire_at         TIMESTAMPTZ NOT NULL,
    used_at           TIMESTAMPTZ,
    order_id          BIGINT
);
CREATE INDEX idx_mkt_coupon_user_customer ON mkt_coupon_user (tenant_id, customer_id, status);

CREATE TABLE mkt_activity (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    name              VARCHAR(100) NOT NULL,
    activity_type     VARCHAR(30) NOT NULL,
    description       VARCHAR(500),
    rule_json         JSONB,
    start_at          TIMESTAMPTZ NOT NULL,
    end_at            TIMESTAMPTZ NOT NULL,
    applicable_stores JSONB,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE mkt_activity_record (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    activity_id       BIGINT NOT NULL REFERENCES mkt_activity(id),
    customer_id       BIGINT,
    order_id          BIGINT,
    card_id           BIGINT,
    discount_amount   NUMERIC(14,2) NOT NULL DEFAULT 0,
    description       VARCHAR(255),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_mkt_activity_record_tenant ON mkt_activity_record (tenant_id, activity_id);

-- ---------------------------------------------------------------------
-- 提成 / 财务
-- ---------------------------------------------------------------------
CREATE TABLE fin_commission_record (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    employee_id       BIGINT NOT NULL,
    order_id          BIGINT NOT NULL,
    order_item_id     BIGINT,
    rule_id           BIGINT,
    rule_name         VARCHAR(100),
    base_amount       NUMERIC(14,2) NOT NULL DEFAULT 0,
    rate              NUMERIC(8,4) NOT NULL DEFAULT 0,
    fixed_amount      NUMERIC(12,2) NOT NULL DEFAULT 0,
    commission_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    settlement_id     BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_fin_comm_record_tenant ON fin_commission_record (tenant_id, employee_id, status);
CREATE INDEX idx_fin_comm_record_order ON fin_commission_record (tenant_id, order_id);

CREATE TABLE fin_commission_adjust (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           BIGINT NOT NULL,
    store_id            BIGINT,
    employee_id         BIGINT NOT NULL,
    order_id            BIGINT,
    commission_record_id BIGINT,
    adjust_type         VARCHAR(30) NOT NULL,
    amount              NUMERIC(14,2) NOT NULL,
    reason              VARCHAR(255),
    settlement_id       BIGINT,
    created_by          BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_fin_comm_adjust_tenant ON fin_commission_adjust (tenant_id, employee_id, settlement_id);

CREATE TABLE fin_commission_settlement (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT,
    employee_id       BIGINT NOT NULL,
    settle_month      VARCHAR(7) NOT NULL,
    total_commission  NUMERIC(14,2) NOT NULL DEFAULT 0,
    adjustment_total  NUMERIC(14,2) NOT NULL DEFAULT 0,
    payable_amount    NUMERIC(14,2) NOT NULL DEFAULT 0,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    approved_by       BIGINT,
    approved_at       TIMESTAMPTZ,
    paid_at           TIMESTAMPTZ,
    remark            VARCHAR(255),
    created_by        BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, employee_id, settle_month)
);

CREATE TABLE fin_commission_settlement_item (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    settlement_id     BIGINT NOT NULL REFERENCES fin_commission_settlement(id),
    item_type         VARCHAR(10) NOT NULL,
    ref_id            BIGINT NOT NULL,
    amount            NUMERIC(14,2) NOT NULL DEFAULT 0
);

CREATE TABLE fin_settlement (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    settle_type       VARCHAR(10) NOT NULL,
    period            VARCHAR(10) NOT NULL,
    revenue           NUMERIC(14,2) NOT NULL DEFAULT 0,
    order_count       INT NOT NULL DEFAULT 0,
    refund_amount     NUMERIC(14,2) NOT NULL DEFAULT 0,
    recharge_amount   NUMERIC(14,2) NOT NULL DEFAULT 0,
    balance_consume   NUMERIC(14,2) NOT NULL DEFAULT 0,
    commission_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
    goods_cost        NUMERIC(14,2) NOT NULL DEFAULT 0,
    gross_profit      NUMERIC(14,2) NOT NULL DEFAULT 0,
    cash_inflow       NUMERIC(14,2) NOT NULL DEFAULT 0,
    snapshot          JSONB,
    created_by        BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, store_id, settle_type, period)
);

-- ---------------------------------------------------------------------
-- 库存
-- ---------------------------------------------------------------------
CREATE TABLE inv_category (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    name              VARCHAR(50) NOT NULL,
    sort_order        INT NOT NULL DEFAULT 0,
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE inv_supplier (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    name              VARCHAR(100) NOT NULL,
    contact_name      VARCHAR(50),
    phone             VARCHAR(30),
    address           VARCHAR(255),
    remark            VARCHAR(255),
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE inv_product (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    category_id       BIGINT REFERENCES inv_category(id),
    name              VARCHAR(100) NOT NULL,
    sku_code          VARCHAR(50) NOT NULL,
    unit              VARCHAR(20) DEFAULT '件',
    spec              VARCHAR(80),
    cost_price        NUMERIC(12,2) NOT NULL DEFAULT 0,
    retail_price      NUMERIC(12,2) NOT NULL DEFAULT 0,
    member_price      NUMERIC(12,2) NOT NULL DEFAULT 0,
    image_url         VARCHAR(255),
    description       VARCHAR(500),
    status            SMALLINT NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uk_inv_product_sku ON inv_product (tenant_id, sku_code) WHERE deleted = FALSE;

CREATE TABLE inv_stock (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    product_id        BIGINT NOT NULL REFERENCES inv_product(id),
    quantity          INT NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    safety_stock      INT NOT NULL DEFAULT 5,
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, store_id, product_id)
);

CREATE TABLE inv_purchase (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    purchase_no       VARCHAR(40) NOT NULL UNIQUE,
    supplier_id       BIGINT,
    total_amount      NUMERIC(14,2) NOT NULL DEFAULT 0,
    status            VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    operator_id       BIGINT,
    remark            VARCHAR(255),
    confirmed_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_inv_purchase_store ON inv_purchase (tenant_id, store_id, created_at DESC);

CREATE TABLE inv_purchase_item (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    purchase_id       BIGINT NOT NULL REFERENCES inv_purchase(id),
    product_id        BIGINT NOT NULL,
    product_name      VARCHAR(100),
    quantity          INT NOT NULL DEFAULT 0,
    cost_price        NUMERIC(12,2) NOT NULL DEFAULT 0,
    amount            NUMERIC(14,2) NOT NULL DEFAULT 0
);

CREATE TABLE inv_stock_record (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    store_id          BIGINT NOT NULL,
    product_id        BIGINT NOT NULL,
    record_type       VARCHAR(20) NOT NULL,
    quantity_change   INT NOT NULL,
    before_qty        INT NOT NULL DEFAULT 0,
    after_qty         INT NOT NULL DEFAULT 0,
    biz_id            BIGINT,
    biz_no            VARCHAR(40),
    remark            VARCHAR(255),
    operator_id       BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_inv_stock_record_tenant ON inv_stock_record (tenant_id, store_id, product_id, created_at DESC);

-- ---------------------------------------------------------------------
-- 报表
-- ---------------------------------------------------------------------
CREATE TABLE rpt_daily_summary (
    id                    BIGSERIAL PRIMARY KEY,
    tenant_id             BIGINT NOT NULL,
    store_id              BIGINT NOT NULL,
    stat_date             DATE NOT NULL,
    revenue               NUMERIC(14,2) NOT NULL DEFAULT 0,
    order_count           INT NOT NULL DEFAULT 0,
    customer_count        INT NOT NULL DEFAULT 0,
    new_customers         INT NOT NULL DEFAULT 0,
    recharge_amount       NUMERIC(14,2) NOT NULL DEFAULT 0,
    refund_amount         NUMERIC(14,2) NOT NULL DEFAULT 0,
    member_balance_consume NUMERIC(14,2) NOT NULL DEFAULT 0,
    avg_order_amount      NUMERIC(14,2) NOT NULL DEFAULT 0,
    goods_cost            NUMERIC(14,2) NOT NULL DEFAULT 0,
    commission_amount     NUMERIC(14,2) NOT NULL DEFAULT 0,
    gross_profit          NUMERIC(14,2) NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, store_id, stat_date)
);

-- ---------------------------------------------------------------------
-- AI 智能经营助手
-- ---------------------------------------------------------------------
CREATE TABLE ai_config (
    id                      BIGSERIAL PRIMARY KEY,
    tenant_id               BIGINT NOT NULL UNIQUE,
    provider                VARCHAR(30) NOT NULL DEFAULT 'OPENAI_COMPATIBLE',
    base_url                VARCHAR(255) NOT NULL DEFAULT 'https://api.deepseek.com/v1',
    model                   VARCHAR(80) NOT NULL DEFAULT 'deepseek-chat',
    api_key_env             VARCHAR(80) NOT NULL DEFAULT 'GLOWDESK_AI_API_KEY',
    timeout_ms              INT NOT NULL DEFAULT 30000,
    input_price_per_1k      NUMERIC(10,6) NOT NULL DEFAULT 0,
    output_price_per_1k     NUMERIC(10,6) NOT NULL DEFAULT 0,
    enabled                 BOOLEAN NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE ai_call_log (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    user_id           BIGINT,
    scene             VARCHAR(30) NOT NULL,
    provider          VARCHAR(30),
    model             VARCHAR(80),
    prompt_tokens     INT NOT NULL DEFAULT 0,
    completion_tokens INT NOT NULL DEFAULT 0,
    total_tokens      INT NOT NULL DEFAULT 0,
    cost              NUMERIC(12,6) NOT NULL DEFAULT 0,
    status            VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    error_msg         VARCHAR(500),
    latency_ms        INT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ai_call_log_tenant ON ai_call_log (tenant_id, created_at DESC);

CREATE TABLE ai_customer_insight (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT NOT NULL,
    customer_id       BIGINT NOT NULL REFERENCES crm_customer(id),
    churn_risk_score  INT NOT NULL DEFAULT 0,
    churn_risk_level  VARCHAR(10) NOT NULL DEFAULT 'LOW',
    portrait_json     JSONB,
    insight_summary   TEXT,
    follow_up_advice  TEXT,
    model             VARCHAR(80),
    generated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, customer_id)
);
