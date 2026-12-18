-- ============================================================
-- 轻舟进销存 LightERP - 系统初始化数据
-- 角色、用户、菜单/权限点、角色权限、默认仓库
-- 默认账号：admin / admin123（超级管理员）
--           purchaser / sales / warehouse / boss 初始密码 123456
-- ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 角色
-- ------------------------------------------------------------
INSERT INTO sys_role (id, role_name, role_code, sort, status, remark) VALUES
(1, '超级管理员', 'ADMIN',     1, 1, '拥有全部权限'),
(2, '采购员',     'PURCHASER', 2, 1, '采购入库、采购退货、付款'),
(3, '销售员',     'SALES',     3, 1, '销售出库、销售退货、收款'),
(4, '仓管员',     'WAREHOUSE', 4, 1, '库存查询、调整、盘点、调拨'),
(5, '老板',       'BOSS',      5, 1, '经营看板与报表只读');

-- ------------------------------------------------------------
-- 用户（密码为 BCrypt 哈希：admin123 / 123456）
-- ------------------------------------------------------------
INSERT INTO sys_user (id, username, password, nickname, phone, email, status, remark) VALUES
(1, 'admin',     '$2b$10$rhwaOjN.GlMvCky1DZhZI.isICPiGmmAJ99VrssUOkx7/bMlrOBHK', '系统管理员', '13800000001', 'admin@lighterp.local',     1, '内置超级管理员'),
(2, 'purchaser', '$2b$10$gzzSHX7YsPFImJCYPnxl7uabJ3aerZXoQ6ynXRZsxP3hu1nb3aPiq', '采购员小采', '13800000002', 'purchaser@lighterp.local', 1, '演示账号'),
(3, 'sales',     '$2b$10$gzzSHX7YsPFImJCYPnxl7uabJ3aerZXoQ6ynXRZsxP3hu1nb3aPiq', '销售员小销', '13800000003', 'sales@lighterp.local',     1, '演示账号'),
(4, 'warehouse', '$2b$10$gzzSHX7YsPFImJCYPnxl7uabJ3aerZXoQ6ynXRZsxP3hu1nb3aPiq', '仓管员小仓', '13800000004', 'warehouse@lighterp.local', 1, '演示账号'),
(5, 'boss',      '$2b$10$gzzSHX7YsPFImJCYPnxl7uabJ3aerZXoQ6ynXRZsxP3hu1nb3aPiq', '老板',       '13800000005', 'boss@lighterp.local',      1, '演示账号');

INSERT INTO sys_user_role (user_id, role_id) VALUES
(1, 1), (2, 2), (3, 3), (4, 4), (5, 5);

-- ------------------------------------------------------------
-- 菜单与权限点
-- menu_type: M 目录 / C 菜单 / F 按钮权限
-- ------------------------------------------------------------
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status) VALUES
-- 目录
(1, 0, '系统管理', 'M', '/system',    NULL, NULL, 'Setting',      1, 1, 1),
(2, 0, '基础资料', 'M', '/basic',     NULL, NULL, 'Goods',        2, 1, 1),
(3, 0, '采购管理', 'M', '/purchase',  NULL, NULL, 'ShoppingCart', 3, 1, 1),
(4, 0, '销售管理', 'M', '/sales',     NULL, NULL, 'Sell',         4, 1, 1),
(5, 0, '库存管理', 'M', '/inventory', NULL, NULL, 'Box',          5, 1, 1),
(6, 0, '报表中心', 'M', '/report',    NULL, NULL, 'DataAnalysis', 6, 1, 1),
(7, 0, '财务管理', 'M', '/finance',   NULL, NULL, 'Money',        7, 1, 1),
(8, 0, '小程序权限', 'M', '/mini-perm', NULL, NULL, 'Iphone',     99, 0, 1),
-- 经营看板（顶级菜单）
(9, 0, '经营看板', 'C', '/dashboard', 'dashboard/index', 'report:dashboard:view', 'Odometer', 0, 1, 1),
-- 系统管理
(10, 1, '用户管理', 'C', '/system/user',    'system/user/index',    'system:user:list',    'User',    1, 1, 1),
(11, 1, '角色管理', 'C', '/system/role',    'system/role/index',    'system:role:list',    'Avatar',  2, 1, 1),
(12, 1, '菜单管理', 'C', '/system/menu',    'system/menu/index',    'system:menu:list',    'Menu',    3, 1, 1),
(13, 1, '操作日志', 'C', '/system/operlog', 'system/operlog/index', 'system:operlog:list', 'Document',4, 1, 1),
(14, 1, '登录日志', 'C', '/system/loginlog','system/loginlog/index','system:loginlog:list','Key',     5, 1, 1),
(15, 10, '用户新增', 'F', NULL, NULL, 'system:user:add',       NULL, 1, 1, 1),
(16, 10, '用户修改', 'F', NULL, NULL, 'system:user:edit',      NULL, 2, 1, 1),
(17, 10, '用户删除', 'F', NULL, NULL, 'system:user:delete',    NULL, 3, 1, 1),
(18, 10, '重置密码', 'F', NULL, NULL, 'system:user:resetPwd',  NULL, 4, 1, 1),
(19, 10, '用户启停', 'F', NULL, NULL, 'system:user:status',    NULL, 5, 1, 1),
(20, 10, '分配角色', 'F', NULL, NULL, 'system:user:role',      NULL, 6, 1, 1),
(21, 11, '角色新增', 'F', NULL, NULL, 'system:role:add',       NULL, 1, 1, 1),
(22, 11, '角色修改', 'F', NULL, NULL, 'system:role:edit',      NULL, 2, 1, 1),
(23, 11, '角色删除', 'F', NULL, NULL, 'system:role:delete',    NULL, 3, 1, 1),
(24, 11, '分配权限', 'F', NULL, NULL, 'system:role:menu',      NULL, 4, 1, 1),
(25, 12, '菜单新增', 'F', NULL, NULL, 'system:menu:add',       NULL, 1, 1, 1),
(26, 12, '菜单修改', 'F', NULL, NULL, 'system:menu:edit',      NULL, 2, 1, 1),
(27, 12, '菜单删除', 'F', NULL, NULL, 'system:menu:delete',    NULL, 3, 1, 1),
(28, 13, '清空日志', 'F', NULL, NULL, 'system:operlog:clear',  NULL, 1, 1, 1),
-- 基础资料
(30, 2, '商品分类',   'C', '/basic/category',  'basic/category/index',  'basic:category:list',  'FolderOpened', 1, 1, 1),
(31, 2, '商品管理',   'C', '/basic/product',   'basic/product/index',   'basic:product:list',   'GoodsFilled',  2, 1, 1),
(32, 2, '客户管理',   'C', '/basic/customer',  'basic/customer/index',  'basic:customer:list',  'UserFilled',   3, 1, 1),
(33, 2, '供应商管理', 'C', '/basic/supplier',  'basic/supplier/index',  'basic:supplier:list',  'OfficeBuilding',4, 1, 1),
(34, 2, '仓库管理',   'C', '/basic/warehouse', 'basic/warehouse/index', 'basic:warehouse:list', 'House',        5, 1, 1),
(40, 30, '分类新增', 'F', NULL, NULL, 'basic:category:add',    NULL, 1, 1, 1),
(41, 30, '分类修改', 'F', NULL, NULL, 'basic:category:edit',   NULL, 2, 1, 1),
(42, 30, '分类删除', 'F', NULL, NULL, 'basic:category:delete', NULL, 3, 1, 1),
(43, 31, '商品新增', 'F', NULL, NULL, 'basic:product:add',     NULL, 1, 1, 1),
(44, 31, '商品修改', 'F', NULL, NULL, 'basic:product:edit',    NULL, 2, 1, 1),
(45, 31, '商品删除', 'F', NULL, NULL, 'basic:product:delete',  NULL, 3, 1, 1),
(46, 31, '商品导入', 'F', NULL, NULL, 'basic:product:import',  NULL, 4, 1, 1),
(47, 31, '商品导出', 'F', NULL, NULL, 'basic:product:export',  NULL, 5, 1, 1),
(48, 31, '商品启停', 'F', NULL, NULL, 'basic:product:status',  NULL, 6, 1, 1),
(49, 31, '文件上传', 'F', NULL, NULL, 'basic:file:upload',     NULL, 7, 1, 1),
(51, 32, '客户新增', 'F', NULL, NULL, 'basic:customer:add',    NULL, 1, 1, 1),
(52, 32, '客户修改', 'F', NULL, NULL, 'basic:customer:edit',   NULL, 2, 1, 1),
(53, 32, '客户删除', 'F', NULL, NULL, 'basic:customer:delete', NULL, 3, 1, 1),
(54, 32, '客户启停', 'F', NULL, NULL, 'basic:customer:status', NULL, 4, 1, 1),
(55, 33, '供应商新增', 'F', NULL, NULL, 'basic:supplier:add',    NULL, 1, 1, 1),
(56, 33, '供应商修改', 'F', NULL, NULL, 'basic:supplier:edit',   NULL, 2, 1, 1),
(57, 33, '供应商删除', 'F', NULL, NULL, 'basic:supplier:delete', NULL, 3, 1, 1),
(58, 33, '供应商启停', 'F', NULL, NULL, 'basic:supplier:status', NULL, 4, 1, 1),
(59, 34, '仓库新增', 'F', NULL, NULL, 'basic:warehouse:add',    NULL, 1, 1, 1),
(60, 34, '仓库修改', 'F', NULL, NULL, 'basic:warehouse:edit',   NULL, 2, 1, 1),
(61, 34, '仓库删除', 'F', NULL, NULL, 'basic:warehouse:delete', NULL, 3, 1, 1),
(62, 34, '仓库启停', 'F', NULL, NULL, 'basic:warehouse:status', NULL, 4, 1, 1),
-- 采购管理
(70, 3, '采购入库', 'C', '/purchase/order',  'purchase/order/index',  'purchase:order:list',  'Download',  1, 1, 1),
(71, 3, '采购退货', 'C', '/purchase/return', 'purchase/return/index', 'purchase:return:list', 'RefreshLeft',2, 1, 1),
(72, 70, '新增',     'F', NULL, NULL, 'purchase:order:add',    NULL, 1, 1, 1),
(73, 70, '修改',     'F', NULL, NULL, 'purchase:order:edit',   NULL, 2, 1, 1),
(74, 70, '删除',     'F', NULL, NULL, 'purchase:order:delete', NULL, 3, 1, 1),
(75, 70, '查看',     'F', NULL, NULL, 'purchase:order:query',  NULL, 4, 1, 1),
(76, 70, '审核',     'F', NULL, NULL, 'purchase:order:audit',  NULL, 5, 1, 1),
(77, 70, '作废',     'F', NULL, NULL, 'purchase:order:void',   NULL, 6, 1, 1),
(78, 70, '付款',     'F', NULL, NULL, 'purchase:order:pay',    NULL, 7, 1, 1),
(79, 71, '新增',     'F', NULL, NULL, 'purchase:return:add',    NULL, 1, 1, 1),
(80, 71, '修改',     'F', NULL, NULL, 'purchase:return:edit',   NULL, 2, 1, 1),
(81, 71, '删除',     'F', NULL, NULL, 'purchase:return:delete', NULL, 3, 1, 1),
(82, 71, '查看',     'F', NULL, NULL, 'purchase:return:query',  NULL, 4, 1, 1),
(83, 71, '审核',     'F', NULL, NULL, 'purchase:return:audit',  NULL, 5, 1, 1),
(84, 71, '作废',     'F', NULL, NULL, 'purchase:return:void',   NULL, 6, 1, 1),
-- 销售管理
(90, 4, '销售出库', 'C', '/sales/order',  'sales/order/index',  'sales:order:list',  'Upload',   1, 1, 1),
(91, 4, '销售退货', 'C', '/sales/return', 'sales/return/index', 'sales:return:list', 'RefreshRight', 2, 1, 1),
(92, 90, '新增',     'F', NULL, NULL, 'sales:order:add',     NULL, 1, 1, 1),
(93, 90, '修改',     'F', NULL, NULL, 'sales:order:edit',    NULL, 2, 1, 1),
(94, 90, '删除',     'F', NULL, NULL, 'sales:order:delete',  NULL, 3, 1, 1),
(95, 90, '查看',     'F', NULL, NULL, 'sales:order:query',   NULL, 4, 1, 1),
(96, 90, '审核',     'F', NULL, NULL, 'sales:order:audit',   NULL, 5, 1, 1),
(97, 90, '作废',     'F', NULL, NULL, 'sales:order:void',    NULL, 6, 1, 1),
(98, 90, '收款',     'F', NULL, NULL, 'sales:order:receipt', NULL, 7, 1, 1),
(99, 91, '新增',     'F', NULL, NULL, 'sales:return:add',     NULL, 1, 1, 1),
(100,91, '修改',     'F', NULL, NULL, 'sales:return:edit',    NULL, 2, 1, 1),
(101,91, '删除',     'F', NULL, NULL, 'sales:return:delete',  NULL, 3, 1, 1),
(102,91, '查看',     'F', NULL, NULL, 'sales:return:query',   NULL, 4, 1, 1),
(103,91, '审核',     'F', NULL, NULL, 'sales:return:audit',   NULL, 5, 1, 1),
(104,91, '作废',     'F', NULL, NULL, 'sales:return:void',    NULL, 6, 1, 1),
-- 库存管理
(110, 5, '库存查询', 'C', '/inventory/stock',    'inventory/stock/index',    'inventory:stock:list',    'Search',   1, 1, 1),
(111, 5, '库存流水', 'C', '/inventory/flow',     'inventory/flow/index',     'inventory:flow:list',     'List',     2, 1, 1),
(112, 5, '库存调整', 'C', '/inventory/adjust',   'inventory/adjust/index',   'inventory:adjust:list',   'EditPen',  3, 1, 1),
(113, 5, '库存盘点', 'C', '/inventory/check',    'inventory/check/index',    'inventory:check:list',    'Finished', 4, 1, 1),
(114, 5, '库存调拨', 'C', '/inventory/transfer', 'inventory/transfer/index', 'inventory:transfer:list', 'Switch',   5, 1, 1),
(115, 5, '库存预警', 'C', '/inventory/warning',  'inventory/warning/index',  'inventory:warning:list',  'Warning',  6, 1, 1),
(116,112, '新增', 'F', NULL, NULL, 'inventory:adjust:add',    NULL, 1, 1, 1),
(117,112, '修改', 'F', NULL, NULL, 'inventory:adjust:edit',   NULL, 2, 1, 1),
(118,112, '删除', 'F', NULL, NULL, 'inventory:adjust:delete', NULL, 3, 1, 1),
(119,112, '查看', 'F', NULL, NULL, 'inventory:adjust:query',  NULL, 4, 1, 1),
(120,112, '审核', 'F', NULL, NULL, 'inventory:adjust:audit',  NULL, 5, 1, 1),
(121,112, '作废', 'F', NULL, NULL, 'inventory:adjust:void',   NULL, 6, 1, 1),
(122,113, '新增', 'F', NULL, NULL, 'inventory:check:add',    NULL, 1, 1, 1),
(123,113, '录入实盘', 'F', NULL, NULL, 'inventory:check:edit',   NULL, 2, 1, 1),
(124,113, '删除', 'F', NULL, NULL, 'inventory:check:delete', NULL, 3, 1, 1),
(125,113, '查看', 'F', NULL, NULL, 'inventory:check:query',  NULL, 4, 1, 1),
(126,113, '审核', 'F', NULL, NULL, 'inventory:check:audit',  NULL, 5, 1, 1),
(127,114, '新增', 'F', NULL, NULL, 'inventory:transfer:add',    NULL, 1, 1, 1),
(128,114, '修改', 'F', NULL, NULL, 'inventory:transfer:edit',   NULL, 2, 1, 1),
(129,114, '删除', 'F', NULL, NULL, 'inventory:transfer:delete', NULL, 3, 1, 1),
(130,114, '查看', 'F', NULL, NULL, 'inventory:transfer:query',  NULL, 4, 1, 1),
(131,114, '审核', 'F', NULL, NULL, 'inventory:transfer:audit',  NULL, 5, 1, 1),
(132,114, '作废', 'F', NULL, NULL, 'inventory:transfer:void',   NULL, 6, 1, 1),
-- 报表中心
(140, 6, '进销存汇总', 'C', '/report/stock-summary', 'report/stock-summary/index', 'report:stock:view',      'Histogram', 1, 1, 1),
(141, 6, '销售报表',   'C', '/report/sales',         'report/sales/index',         'report:sales:view',      'TrendCharts',2, 1, 1),
(142, 6, '采购报表',   'C', '/report/purchase',      'report/purchase/index',      'report:purchase:view',   'PieChart',  3, 1, 1),
(143, 6, '毛利报表',   'C', '/report/profit',        'report/profit/index',        'report:profit:view',     'Coin',      4, 1, 1),
(144, 6, '应收应付',   'C', '/report/receivable',    'report/receivable/index',    'report:receivable:view', 'Wallet',    5, 1, 1),
(145, 6, '导出报表',   'F', NULL, NULL, 'report:export', NULL, 6, 1, 1),
-- 财务管理
(150, 7, '收付款记录', 'C', '/finance/payment', 'finance/payment/index', 'finance:payment:list', 'Tickets', 1, 1, 1),
(151, 150, '查看详情', 'F', NULL, NULL, 'finance:payment:query', NULL, 1, 1, 1),
-- 小程序权限点
(160, 8, '库存查看',   'F', NULL, NULL, 'mini:stock:view',   NULL, 1, 1, 1),
(161, 8, '扫码出入库', 'F', NULL, NULL, 'mini:stock:scan',   NULL, 2, 1, 1),
(162, 8, '移动开单',   'F', NULL, NULL, 'mini:sale:create',  NULL, 3, 1, 1),
(163, 8, '库存盘点',   'F', NULL, NULL, 'mini:check:do',     NULL, 4, 1, 1),
(164, 8, '单据查看',   'F', NULL, NULL, 'mini:order:view',   NULL, 5, 1, 1),
(165, 8, '单据作废',   'F', NULL, NULL, 'mini:order:void',   NULL, 6, 1, 1),
(166, 8, '经营简报',   'F', NULL, NULL, 'mini:report:view',  NULL, 7, 1, 1);

-- ------------------------------------------------------------
-- 角色-菜单权限
-- 规则：ADMIN 拥有全部；其他角色 = 全部目录(M) + 指定权限点（含菜单 C 的 list 权限与按钮 F 权限）
-- ------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r CROSS JOIN sys_menu m WHERE r.role_code = 'ADMIN';

-- 采购员 PURCHASER
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'PURCHASER'
  AND (m.menu_type = 'M' OR m.perms IN (
    'basic:category:list','basic:product:list','basic:customer:list','basic:supplier:list','basic:warehouse:list',
    'purchase:order:list','purchase:order:add','purchase:order:edit','purchase:order:delete','purchase:order:query','purchase:order:audit','purchase:order:void','purchase:order:pay',
    'purchase:return:list','purchase:return:add','purchase:return:edit','purchase:return:delete','purchase:return:query','purchase:return:audit','purchase:return:void',
    'finance:payment:list','finance:payment:query',
    'inventory:stock:list','inventory:flow:list','inventory:warning:list',
    'report:stock:view','report:purchase:view','report:export',
    'mini:stock:view','mini:order:view'
  ));

-- 销售员 SALES
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'SALES'
  AND (m.menu_type = 'M' OR m.perms IN (
    'basic:category:list','basic:product:list','basic:customer:list','basic:supplier:list','basic:warehouse:list',
    'sales:order:list','sales:order:add','sales:order:edit','sales:order:delete','sales:order:query','sales:order:audit','sales:order:void','sales:order:receipt',
    'sales:return:list','sales:return:add','sales:return:edit','sales:return:delete','sales:return:query','sales:return:audit','sales:return:void',
    'finance:payment:list','finance:payment:query',
    'inventory:stock:list','inventory:flow:list','inventory:warning:list',
    'report:stock:view','report:sales:view','report:profit:view','report:receivable:view','report:export',
    'mini:stock:view','mini:order:view','mini:sale:create'
  ));

-- 仓管员 WAREHOUSE
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'WAREHOUSE'
  AND (m.menu_type = 'M' OR m.perms IN (
    'basic:category:list','basic:product:list','basic:customer:list','basic:supplier:list','basic:warehouse:list',
    'purchase:order:list','purchase:order:query','purchase:return:list','purchase:return:query',
    'sales:order:list','sales:order:query','sales:return:list','sales:return:query',
    'finance:payment:list','finance:payment:query',
    'inventory:stock:list','inventory:flow:list','inventory:warning:list',
    'inventory:adjust:list','inventory:adjust:add','inventory:adjust:edit','inventory:adjust:delete','inventory:adjust:query','inventory:adjust:audit','inventory:adjust:void',
    'inventory:check:list','inventory:check:add','inventory:check:edit','inventory:check:delete','inventory:check:query','inventory:check:audit',
    'inventory:transfer:list','inventory:transfer:add','inventory:transfer:edit','inventory:transfer:delete','inventory:transfer:query','inventory:transfer:audit','inventory:transfer:void',
    'report:stock:view','report:export',
    'mini:stock:view','mini:stock:scan','mini:check:do','mini:order:view','mini:order:void'
  ));

-- 老板 BOSS
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'BOSS'
  AND (m.menu_type = 'M' OR m.perms IN (
    'basic:category:list','basic:product:list','basic:customer:list','basic:supplier:list','basic:warehouse:list',
    'purchase:order:list','purchase:order:query','purchase:return:list','purchase:return:query',
    'sales:order:list','sales:order:query','sales:return:list','sales:return:query',
    'finance:payment:list','finance:payment:query',
    'inventory:stock:list','inventory:flow:list','inventory:warning:list',
    'inventory:adjust:list','inventory:adjust:query','inventory:check:list','inventory:check:query','inventory:transfer:list','inventory:transfer:query',
    'report:dashboard:view','report:stock:view','report:sales:view','report:purchase:view','report:profit:view','report:receivable:view','report:export',
    'mini:stock:view','mini:order:view','mini:report:view'
  ));

-- ------------------------------------------------------------
-- 默认仓库
-- ------------------------------------------------------------
INSERT INTO bas_warehouse (id, code, name, manager, phone, address, is_default, status, remark) VALUES
(1, 'WH001', '主仓库', '小仓', '13800000004', '总部仓库', 1, 1, '默认仓库');
