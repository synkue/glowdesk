-- 平台端按钮权限（补充 V2 缺失的平台操作权限并授权给平台管理员角色）
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, perms, sort_order) VALUES
(5, 2, '租户编辑', 'BUTTON', 'platform:tenant:edit', 1),
(6, 3, '套餐编辑', 'BUTTON', 'platform:plan:edit', 2),
(7, 4, '平台日志查看', 'BUTTON', 'platform:log:list', 3),
(8, 2, '租户列表', 'BUTTON', 'platform:tenant:list', 4);

INSERT INTO sys_role_menu (role_id, menu_id) VALUES
(1, 5), (1, 6), (1, 7), (1, 8);
