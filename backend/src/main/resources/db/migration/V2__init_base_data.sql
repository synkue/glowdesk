-- =====================================================================
-- GlowDesk 基础初始化数据（套餐 / 菜单权限 / 平台管理员 / 字典）
-- 测试账号：platform_admin / Admin@123456（BCrypt 加密存储）
-- =====================================================================

INSERT INTO ten_plan (id, plan_code, plan_name, description, price_monthly, price_yearly, max_stores, max_employees, features, trial_days, status, sort_order) VALUES
(1, 'TRIAL', '免费体验版', '适合单店体验试用，14 天全功能体验', 0, 0, 1, 5, '["CRM","APPOINTMENT","MEMBER","ORDER","REPORT"]', 14, 1, 1),
(2, 'BASIC', '基础版', '适合单店日常经营管理', 299, 2990, 1, 15, '["CRM","APPOINTMENT","MEMBER","ORDER","MARKETING","REPORT"]', 0, 1, 2),
(3, 'PRO', '专业版', '适合连锁多门店经营管理', 699, 6990, 3, 50, '["CRM","APPOINTMENT","MEMBER","ORDER","MARKETING","COMMISSION","FINANCE","INVENTORY","REPORT","MULTI_STORE"]', 0, 1, 3),
(4, 'ENTERPRISE', '企业版', '全功能旗舰版，含 AI 智能经营助手', 1599, 15990, 20, 500, '["CRM","APPOINTMENT","MEMBER","ORDER","MARKETING","COMMISSION","FINANCE","INVENTORY","REPORT","AI","MULTI_STORE"]', 0, 1, 4);
SELECT setval('ten_plan_id_seq', (SELECT MAX(id) FROM ten_plan));

-- 菜单：平台端
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort_order, visible) VALUES
(1, 0, '平台概览', 'MENU', '/platform/dashboard', 'platform/Dashboard', 'platform:dashboard:view', 'DataBoard', 1, TRUE),
(2, 0, '租户管理', 'MENU', '/platform/tenants', 'platform/Tenants', 'platform:tenant:list', 'OfficeBuilding', 2, TRUE),
(3, 0, '套餐管理', 'MENU', '/platform/plans', 'platform/Plans', 'platform:plan:list', 'PriceTag', 3, TRUE),
(4, 0, '平台日志', 'MENU', '/platform/logs', 'platform/Logs', 'platform:log:list', 'Document', 4, TRUE);

-- 菜单：租户端
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort_order, visible) VALUES
(100, 0, '经营驾驶舱', 'MENU', '/dashboard', 'dashboard/Index', 'dashboard:view', 'Odometer', 1, TRUE),

(200, 0, '客户中心', 'DIR', '/crm', NULL, NULL, 'User', 2, TRUE),
(201, 200, '客户列表', 'MENU', '/crm/customers', 'crm/Customers', 'crm:customer:list', 'UserFilled', 1, TRUE),
(202, 200, '客户回访', 'MENU', '/crm/follow-ups', 'crm/FollowUps', 'crm:followup:list', 'ChatDotRound', 2, TRUE),

(300, 0, '预约排班', 'DIR', '/appointment-center', NULL, NULL, 'Calendar', 3, TRUE),
(301, 300, '预约管理', 'MENU', '/appointments', 'appointment/Index', 'appointment:list', 'Calendar', 1, TRUE),
(302, 300, '员工排班', 'MENU', '/schedules', 'schedule/Index', 'schedule:list', 'Clock', 2, TRUE),

(400, 0, '门店与服务', 'DIR', '/store-center', NULL, NULL, 'Shop', 4, TRUE),
(401, 400, '门店管理', 'MENU', '/stores', 'store/Index', 'store:list', 'Shop', 1, TRUE),
(402, 400, '服务项目', 'MENU', '/services', 'service/Index', 'service:list', 'Goods', 2, TRUE),
(403, 400, '员工管理', 'MENU', '/employees', 'employee/Index', 'employee:list', 'Avatar', 3, TRUE),

(500, 0, '会员与营销', 'DIR', '/member-center', NULL, NULL, 'Present', 5, TRUE),
(501, 500, '会员管理', 'MENU', '/members', 'member/Index', 'member:list', 'CreditCard', 1, TRUE),
(502, 500, '营销管理', 'MENU', '/marketing', 'marketing/Index', 'marketing:list', 'Ticket', 2, TRUE),

(600, 0, '收银与订单', 'DIR', '/trade-center', NULL, NULL, 'Money', 6, TRUE),
(601, 600, '收银开单', 'MENU', '/cashier', 'cashier/Index', 'order:cashier', 'ShoppingCart', 1, TRUE),
(602, 600, '订单管理', 'MENU', '/orders', 'order/Index', 'order:list', 'List', 2, TRUE),
(603, 600, '退款管理', 'MENU', '/refunds', 'order/Refunds', 'refund:list', 'RefreshLeft', 3, TRUE),

(700, 0, '业绩财务', 'DIR', '/finance-center', NULL, NULL, 'TrendCharts', 7, TRUE),
(701, 700, '员工业绩', 'MENU', '/performance', 'finance/Performance', 'commission:view', 'Medal', 1, TRUE),
(702, 700, '提成结算', 'MENU', '/settlements', 'finance/Settlements', 'commission:settle', 'Wallet', 2, TRUE),
(703, 700, '财务报表', 'MENU', '/finance-report', 'finance/Index', 'finance:view', 'DataAnalysis', 3, TRUE),

(800, 0, '库存管理', 'MENU', '/inventory', 'inventory/Index', 'inventory:list', 'Box', 8, TRUE),
(900, 0, 'AI 智能分析', 'MENU', '/ai', 'ai/Index', 'ai:view', 'MagicStick', 9, TRUE),

(1000, 0, '系统设置', 'DIR', '/system-center', NULL, NULL, 'Setting', 10, TRUE),
(1001, 1000, '用户管理', 'MENU', '/system/users', 'system/Users', 'system:user:list', 'User', 1, TRUE),
(1002, 1000, '角色权限', 'MENU', '/system/roles', 'system/Roles', 'system:role:list', 'Lock', 2, TRUE),
(1003, 1000, '菜单管理', 'MENU', '/system/menus', 'system/Menus', 'system:menu:list', 'Menu', 3, TRUE),
(1004, 1000, '部门岗位', 'MENU', '/system/org', 'system/Org', 'system:dept:list', 'OfficeBuilding', 4, TRUE),
(1005, 1000, '字典与参数', 'MENU', '/system/config', 'system/Config', 'system:dict:list', 'Collection', 5, TRUE),
(1006, 1000, '日志管理', 'MENU', '/system/logs', 'system/Logs', 'system:log:list', 'Document', 6, TRUE),
(1007, 1000, '文件管理', 'MENU', '/system/files', 'system/Files', 'system:file:list', 'Folder', 7, TRUE);

-- 按钮权限
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, perms, sort_order) VALUES
(20101, 201, '新增客户', 'BUTTON', 'crm:customer:add', 1),
(20102, 201, '编辑客户', 'BUTTON', 'crm:customer:edit', 2),
(20103, 201, '删除客户', 'BUTTON', 'crm:customer:delete', 3),
(20104, 201, '客户详情', 'BUTTON', 'crm:customer:view', 4),
(20201, 202, '新增跟进', 'BUTTON', 'crm:followup:add', 1),
(20202, 202, '编辑任务', 'BUTTON', 'crm:followup:edit', 2),
(30101, 301, '新建预约', 'BUTTON', 'appointment:add', 1),
(30102, 301, '编辑预约', 'BUTTON', 'appointment:edit', 2),
(30103, 301, '预约状态流转', 'BUTTON', 'appointment:status', 3),
(30201, 302, '排班编辑', 'BUTTON', 'schedule:edit', 1),
(30202, 302, '排班假勤管理', 'BUTTON', 'schedule:leave', 2),
(40101, 401, '门店编辑', 'BUTTON', 'store:edit', 1),
(40201, 402, '服务编辑', 'BUTTON', 'service:edit', 1),
(40301, 403, '员工编辑', 'BUTTON', 'employee:edit', 1),
(50101, 501, '会员充值', 'BUTTON', 'member:recharge', 1),
(50102, 501, '会员卡编辑', 'BUTTON', 'member:edit', 2),
(50103, 501, '会员退款', 'BUTTON', 'member:refund', 3),
(50104, 501, '会员等级', 'BUTTON', 'member:level', 4),
(50201, 502, '营销编辑', 'BUTTON', 'marketing:edit', 1),
(50202, 502, '优惠券发放', 'BUTTON', 'marketing:issue', 2),
(60101, 601, '改价权限', 'BUTTON', 'order:discount', 1),
(60301, 603, '退款申请', 'BUTTON', 'refund:apply', 1),
(60302, 603, '退款审核', 'BUTTON', 'refund:audit', 2),
(70101, 701, '提成规则', 'BUTTON', 'commission:rule', 1),
(70201, 702, '提成审核', 'BUTTON', 'commission:approve', 1),
(70301, 703, '日结月结', 'BUTTON', 'finance:settle', 1),
(70302, 703, '财务报表导出', 'BUTTON', 'finance:export', 1),
(80001, 800, '商品与库存编辑', 'BUTTON', 'inventory:edit', 1),
(80002, 800, '采购入库', 'BUTTON', 'inventory:purchase', 2),
(80003, 800, '库存调整', 'BUTTON', 'inventory:adjust', 3),
(90001, 900, 'AI 分析', 'BUTTON', 'ai:analyze', 1),
(90002, 900, 'AI 配置', 'BUTTON', 'ai:config', 2),
(100101, 1001, '用户编辑', 'BUTTON', 'system:user:edit', 1),
(100201, 1002, '角色编辑', 'BUTTON', 'system:role:edit', 1),
(100401, 1004, '部门岗位编辑', 'BUTTON', 'system:dept:edit', 1),
(100501, 1005, '字典编辑', 'BUTTON', 'system:dict:edit', 1),
(100502, 1005, '参数编辑', 'BUTTON', 'system:config:edit', 1),
(100701, 1007, '文件上传', 'BUTTON', 'system:file:upload', 1);
SELECT setval('sys_menu_id_seq', (SELECT MAX(id) FROM sys_menu));

-- 平台超级管理员角色与账号
INSERT INTO sys_role (id, tenant_id, role_code, role_name, description, data_scope, status)
VALUES (1, NULL, 'PLATFORM_ADMIN', '平台超级管理员', '拥有平台侧全部管理权限', 'ALL', 1);
SELECT setval('sys_role_id_seq', (SELECT MAX(id) FROM sys_role));

INSERT INTO sys_user (id, tenant_id, username, password, nickname, phone, user_type, status)
VALUES (1, NULL, 'platform_admin', '$2a$10$/98F41d7Vcsw8alkPy9UxONit6mHUsezZ9aENBF.8w3wv8oxBvkr2', '平台管理员', '13800000000', 'PLATFORM', 1);
SELECT setval('sys_user_id_seq', (SELECT MAX(id) FROM sys_user));

INSERT INTO sys_user_role (user_id, role_id) VALUES (1, 1);
INSERT INTO sys_role_menu (role_id, menu_id) VALUES (1, 1), (1, 2), (1, 3), (1, 4);

-- 字典类型与字典数据（全局）
INSERT INTO sys_dict_type (dict_name, dict_type, remark) VALUES
('客户来源', 'customer_source', '客户来源渠道'),
('客户性别', 'customer_gender', '客户性别'),
('会员卡类型', 'card_type', '会员卡类型'),
('支付渠道', 'pay_channel', '订单支付渠道'),
('预约状态', 'appointment_status', '预约状态'),
('订单状态', 'order_status', '订单状态'),
('请假类型', 'leave_type', '员工请假类型'),
('跟进方式', 'follow_type', '客户跟进回访方式'),
('回访任务类型', 'visit_task_type', '客户回访任务类型'),
('优惠券类型', 'coupon_type', '营销优惠券类型'),
('活动类型', 'activity_type', '营销活动类型'),
('商品单位', 'product_unit', '商品计量单位'),
('会员卡状态', 'member_card_status', '会员卡状态');

INSERT INTO sys_dict_data (dict_type, dict_label, dict_value, sort_order, tag_type) VALUES
('customer_source', '自然到店', 'WALK_IN', 1, 'info'),
('customer_source', '老客推荐', 'REFERRAL', 2, 'success'),
('customer_source', '美团点评', 'MEITUAN', 3, 'warning'),
('customer_source', '抖音团购', 'DOUYIN', 4, 'danger'),
('customer_source', '小红书', 'XIAOHONGSHU', 5, 'danger'),
('customer_source', '微信私域', 'WECHAT', 6, 'success'),
('customer_source', '电话预约', 'PHONE', 7, 'info'),
('customer_source', '广告投放', 'AD', 8, 'warning'),
('customer_gender', '女', 'FEMALE', 1, 'danger'),
('customer_gender', '男', 'MALE', 2, 'primary'),
('customer_gender', '未知', 'UNKNOWN', 3, 'info'),
('card_type', '储值卡', 'STORED_VALUE', 1, 'warning'),
('card_type', '次卡', 'TIMES', 2, 'success'),
('card_type', '套餐卡', 'PACKAGE', 3, 'primary'),
('pay_channel', '现金', 'CASH', 1, 'info'),
('pay_channel', '微信支付', 'WECHAT', 2, 'success'),
('pay_channel', '支付宝', 'ALIPAY', 3, 'primary'),
('pay_channel', '银行卡', 'BANK_CARD', 4, 'info'),
('pay_channel', '储值卡余额', 'MEMBER_BALANCE', 5, 'warning'),
('pay_channel', '次卡/套餐核销', 'TIMES_CARD', 6, 'success'),
('appointment_status', '待确认', 'PENDING', 1, 'info'),
('appointment_status', '已确认', 'CONFIRMED', 2, 'primary'),
('appointment_status', '已到店', 'ARRIVED', 3, 'warning'),
('appointment_status', '服务中', 'IN_SERVICE', 4, 'warning'),
('appointment_status', '已完成', 'COMPLETED', 5, 'success'),
('appointment_status', '已取消', 'CANCELLED', 6, 'info'),
('appointment_status', '未到店', 'NO_SHOW', 7, 'danger'),
('order_status', '挂单', 'HOLD', 1, 'info'),
('order_status', '待支付', 'UNPAID', 2, 'warning'),
('order_status', '已支付', 'PAID', 3, 'success'),
('order_status', '部分退款', 'PARTIAL_REFUNDED', 4, 'warning'),
('order_status', '已退款', 'REFUNDED', 5, 'danger'),
('order_status', '已取消', 'CANCELLED', 6, 'info'),
('leave_type', '年假', 'ANNUAL', 1, 'success'),
('leave_type', '病假', 'SICK', 2, 'warning'),
('leave_type', '事假', 'PERSONAL', 3, 'info'),
('leave_type', '其他', 'OTHER', 4, 'info'),
('follow_type', '电话回访', 'PHONE', 1, 'primary'),
('follow_type', '微信回访', 'WECHAT', 2, 'success'),
('follow_type', '到店面谈', 'VISIT', 3, 'warning'),
('follow_type', 'AI 建议回访', 'AI', 4, 'danger'),
('visit_task_type', '服务后回访', 'AFTER_SERVICE', 1, 'primary'),
('visit_task_type', '生日回访', 'BIRTHDAY', 2, 'danger'),
('visit_task_type', '沉睡客户唤醒', 'SLEEPING', 3, 'warning'),
('visit_task_type', '会员卡到期提醒', 'CARD_EXPIRE', 4, 'warning'),
('visit_task_type', '预约未到店回访', 'NO_SHOW', 5, 'info'),
('coupon_type', '满减券', 'FULL_REDUCTION', 1, 'warning'),
('coupon_type', '折扣券', 'DISCOUNT', 2, 'success'),
('coupon_type', '代金券', 'CASH', 3, 'primary'),
('activity_type', '满减活动', 'FULL_REDUCTION', 1, 'warning'),
('activity_type', '折扣活动', 'DISCOUNT', 2, 'success'),
('activity_type', '新客优惠', 'NEW_CUSTOMER', 3, 'primary'),
('activity_type', '会员生日活动', 'BIRTHDAY', 4, 'danger'),
('activity_type', '储值赠送活动', 'RECHARGE_GIFT', 5, 'warning'),
('activity_type', '套餐促销', 'PACKAGE_PROMO', 6, 'primary'),
('activity_type', '积分兑换', 'POINTS_EXCHANGE', 7, 'info'),
('product_unit', '件', '件', 1, NULL),
('product_unit', '瓶', '瓶', 2, NULL),
('product_unit', '盒', '盒', 3, NULL),
('product_unit', '支', '支', 4, NULL),
('product_unit', '套', '套', 5, NULL),
('member_card_status', '正常', 'ACTIVE', 1, 'success'),
('member_card_status', '已冻结', 'FROZEN', 2, 'info'),
('member_card_status', '已过期', 'EXPIRED', 3, 'warning'),
('member_card_status', '已退卡', 'REFUNDED', 4, 'danger');
