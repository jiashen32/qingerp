-- ============================================================
-- 轻舟进销存 LightERP - 数据库表结构
-- 数据库：MySQL 8+/9, utf8mb4
-- 说明：本文件仅包含建表语句，导入时由调用方指定目标数据库
--       （如 mysql lighterp < 01_schema.sql）
-- ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 1. 系统管理
-- ------------------------------------------------------------

DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username        VARCHAR(50)  NOT NULL COMMENT '用户名',
  password        VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
  nickname        VARCHAR(50)  NOT NULL COMMENT '昵称',
  avatar          VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
  phone           VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  email           VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  openid          VARCHAR(64)  DEFAULT NULL COMMENT '微信小程序 openid（绑定后写入）',
  status          TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0停用',
  last_login_time DATETIME     DEFAULT NULL COMMENT '最后登录时间',
  remark          VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_by       BIGINT       DEFAULT NULL COMMENT '创建人',
  create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by       BIGINT       DEFAULT NULL COMMENT '更新人',
  update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除 0未删 1已删',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  UNIQUE KEY uk_openid (openid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户';

DROP TABLE IF EXISTS sys_role;
CREATE TABLE sys_role (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_name   VARCHAR(50)  NOT NULL COMMENT '角色名称',
  role_code   VARCHAR(50)  NOT NULL COMMENT '角色编码',
  sort        INT          NOT NULL DEFAULT 0 COMMENT '排序',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0停用',
  remark      VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统角色';

DROP TABLE IF EXISTS sys_user_role;
CREATE TABLE sys_user_role (
  id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  role_id BIGINT NOT NULL COMMENT '角色ID',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_role_id (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关联';

DROP TABLE IF EXISTS sys_menu;
CREATE TABLE sys_menu (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父菜单ID（0为顶级）',
  menu_name   VARCHAR(50)  NOT NULL COMMENT '菜单名称',
  menu_type   CHAR(1)      NOT NULL COMMENT '类型 M目录 C菜单 F按钮',
  path        VARCHAR(200) DEFAULT NULL COMMENT '路由地址',
  component   VARCHAR(200) DEFAULT NULL COMMENT '组件路径',
  perms       VARCHAR(100) DEFAULT NULL COMMENT '权限标识',
  icon        VARCHAR(100) DEFAULT NULL COMMENT '图标',
  sort        INT          NOT NULL DEFAULT 0 COMMENT '排序',
  visible     TINYINT      NOT NULL DEFAULT 1 COMMENT '是否显示 1显示 0隐藏',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0停用',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_parent_id (parent_id),
  KEY idx_perms (perms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜单与权限点';

DROP TABLE IF EXISTS sys_role_menu;
CREATE TABLE sys_role_menu (
  id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_id BIGINT NOT NULL COMMENT '角色ID',
  menu_id BIGINT NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_menu (role_id, menu_id),
  KEY idx_menu_id (menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色菜单关联';

DROP TABLE IF EXISTS sys_oper_log;
CREATE TABLE sys_oper_log (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  title          VARCHAR(100) NOT NULL COMMENT '日志标题',
  business_type  VARCHAR(20)  DEFAULT NULL COMMENT '业务类型',
  method         VARCHAR(200) DEFAULT NULL COMMENT '调用方法',
  request_method VARCHAR(10)  DEFAULT NULL COMMENT 'HTTP方法',
  oper_id        BIGINT       DEFAULT NULL COMMENT '操作用户ID',
  oper_name      VARCHAR(50)  DEFAULT NULL COMMENT '操作用户名',
  oper_url       VARCHAR(255) DEFAULT NULL COMMENT '请求URL',
  oper_ip        VARCHAR(64)  DEFAULT NULL COMMENT '请求IP',
  oper_param     VARCHAR(2000) DEFAULT NULL COMMENT '请求参数（脱敏并截断）',
  json_result    VARCHAR(2000) DEFAULT NULL COMMENT '返回结果（截断）',
  status         TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0成功 1失败',
  error_msg      VARCHAR(2000) DEFAULT NULL COMMENT '错误信息',
  cost_time      BIGINT       DEFAULT 0 COMMENT '耗时(ms)',
  oper_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_oper_time (oper_time),
  KEY idx_oper_id (oper_id),
  KEY idx_title (title)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志';

DROP TABLE IF EXISTS sys_login_log;
CREATE TABLE sys_login_log (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username   VARCHAR(50)  DEFAULT NULL COMMENT '用户名',
  ip         VARCHAR(64)  DEFAULT NULL COMMENT '登录IP',
  user_agent VARCHAR(500) DEFAULT NULL COMMENT '浏览器UA',
  status     TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0成功 1失败',
  msg        VARCHAR(255) DEFAULT NULL COMMENT '提示信息',
  login_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登录时间',
  PRIMARY KEY (id),
  KEY idx_login_time (login_time),
  KEY idx_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录日志';

-- ------------------------------------------------------------
-- 2. 基础资料
-- ------------------------------------------------------------

DROP TABLE IF EXISTS bas_category;
CREATE TABLE bas_category (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  parent_id   BIGINT      NOT NULL DEFAULT 0 COMMENT '父分类ID（0为顶级）',
  name        VARCHAR(50) NOT NULL COMMENT '分类名称',
  sort        INT         NOT NULL DEFAULT 0 COMMENT '排序',
  status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  create_by   BIGINT      DEFAULT NULL COMMENT '创建人',
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by   BIGINT      DEFAULT NULL COMMENT '更新人',
  update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted     TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  KEY idx_parent_id (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类';

DROP TABLE IF EXISTS bas_product;
CREATE TABLE bas_product (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  sku_no         VARCHAR(50)   NOT NULL COMMENT '商品编码',
  name           VARCHAR(100)  NOT NULL COMMENT '商品名称',
  category_id    BIGINT        DEFAULT NULL COMMENT '分类ID',
  spec           VARCHAR(100)  DEFAULT NULL COMMENT '规格',
  unit           VARCHAR(20)   DEFAULT NULL COMMENT '单位',
  barcode        VARCHAR(64)   DEFAULT NULL COMMENT '条码',
  purchase_price DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '参考进价',
  sale_price     DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '参考售价',
  min_stock      DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '库存下限',
  max_stock      DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '库存上限（0表示不设上限）',
  image          VARCHAR(255)  DEFAULT NULL COMMENT '商品图片',
  status         TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  remark         VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  create_by      BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by      BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted        TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sku_no (sku_no),
  KEY idx_barcode (barcode),
  KEY idx_category_id (category_id),
  KEY idx_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品档案';

DROP TABLE IF EXISTS bas_customer;
CREATE TABLE bas_customer (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  code           VARCHAR(50)   NOT NULL COMMENT '客户编码',
  name           VARCHAR(100)  NOT NULL COMMENT '客户名称',
  contact        VARCHAR(50)   DEFAULT NULL COMMENT '联系人',
  phone          VARCHAR(20)   DEFAULT NULL COMMENT '联系电话',
  address        VARCHAR(255)  DEFAULT NULL COMMENT '地址',
  credit_limit   DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '信用额度',
  init_receivable DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '期初应收',
  status         TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  remark         VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  create_by      BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by      BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted        TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户';

DROP TABLE IF EXISTS bas_supplier;
CREATE TABLE bas_supplier (
  id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  code         VARCHAR(50)   NOT NULL COMMENT '供应商编码',
  name         VARCHAR(100)  NOT NULL COMMENT '供应商名称',
  contact      VARCHAR(50)   DEFAULT NULL COMMENT '联系人',
  phone        VARCHAR(20)   DEFAULT NULL COMMENT '联系电话',
  address      VARCHAR(255)  DEFAULT NULL COMMENT '地址',
  init_payable DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '期初应付',
  status       TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  remark       VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  create_by    BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by    BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted      TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商';

DROP TABLE IF EXISTS bas_warehouse;
CREATE TABLE bas_warehouse (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  code        VARCHAR(50)  NOT NULL COMMENT '仓库编码',
  name        VARCHAR(100) NOT NULL COMMENT '仓库名称',
  manager     VARCHAR(50)  DEFAULT NULL COMMENT '负责人',
  phone       VARCHAR(20)  DEFAULT NULL COMMENT '联系电话',
  address     VARCHAR(255) DEFAULT NULL COMMENT '地址',
  is_default  TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认仓库 1是 0否',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  remark      VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_by   BIGINT       DEFAULT NULL COMMENT '创建人',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by   BIGINT       DEFAULT NULL COMMENT '更新人',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_is_default (is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='仓库';

-- ------------------------------------------------------------
-- 3. 采购管理
-- ------------------------------------------------------------

DROP TABLE IF EXISTS pur_order;
CREATE TABLE pur_order (
  id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_no     VARCHAR(40)   NOT NULL COMMENT '采购入库单号',
  supplier_id  BIGINT        NOT NULL COMMENT '供应商ID',
  warehouse_id BIGINT        NOT NULL COMMENT '入库仓库ID',
  order_date   DATE          NOT NULL COMMENT '单据业务日期',
  handler_id   BIGINT        DEFAULT NULL COMMENT '经办人ID',
  total_qty    DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '总数量',
  total_amount DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '总金额',
  paid_amount  DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '已付金额',
  status       TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已入库 2已作废',
  remark       VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  audit_by     BIGINT        DEFAULT NULL COMMENT '审核人',
  audit_time   DATETIME      DEFAULT NULL COMMENT '审核时间',
  create_by    BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by    BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted      TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_supplier_id (supplier_id),
  KEY idx_warehouse_id (warehouse_id),
  KEY idx_order_date (order_date),
  KEY idx_status (status),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购入库单';

DROP TABLE IF EXISTS pur_order_item;
CREATE TABLE pur_order_item (
  id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_id   BIGINT        NOT NULL COMMENT '采购入库单ID',
  product_id BIGINT        NOT NULL COMMENT '商品ID',
  qty        DECIMAL(14,3) NOT NULL COMMENT '数量',
  price      DECIMAL(14,4) NOT NULL COMMENT '单价',
  amount     DECIMAL(16,2) NOT NULL COMMENT '金额',
  remark     VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购入库单明细';

DROP TABLE IF EXISTS pur_return;
CREATE TABLE pur_return (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  return_no       VARCHAR(40)   NOT NULL COMMENT '采购退货单号',
  source_order_id BIGINT        NOT NULL COMMENT '原采购入库单ID',
  supplier_id     BIGINT        NOT NULL COMMENT '供应商ID',
  warehouse_id    BIGINT        NOT NULL COMMENT '退货仓库ID',
  return_date     DATE          NOT NULL COMMENT '退货业务日期',
  handler_id      BIGINT        DEFAULT NULL COMMENT '经办人ID',
  total_qty       DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '总数量',
  total_amount    DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '总金额',
  status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已退货 2已作废',
  remark          VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  audit_by        BIGINT        DEFAULT NULL COMMENT '审核人',
  audit_time      DATETIME      DEFAULT NULL COMMENT '审核时间',
  create_by       BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by       BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_return_no (return_no),
  KEY idx_source_order_id (source_order_id),
  KEY idx_supplier_id (supplier_id),
  KEY idx_return_date (return_date),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购退货单';

DROP TABLE IF EXISTS pur_return_item;
CREATE TABLE pur_return_item (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  return_id      BIGINT        NOT NULL COMMENT '采购退货单ID',
  source_item_id BIGINT        NOT NULL COMMENT '原采购入库单明细ID',
  product_id     BIGINT        NOT NULL COMMENT '商品ID',
  qty            DECIMAL(14,3) NOT NULL COMMENT '退货数量',
  price          DECIMAL(14,4) NOT NULL COMMENT '退货单价',
  amount         DECIMAL(16,2) NOT NULL COMMENT '退货金额',
  cost_price     DECIMAL(14,4) DEFAULT NULL COMMENT '出库成本价（审核时记录）',
  cost_amount    DECIMAL(16,2) DEFAULT NULL COMMENT '出库成本金额（审核时记录）',
  PRIMARY KEY (id),
  KEY idx_return_id (return_id),
  KEY idx_source_item_id (source_item_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='采购退货单明细';

-- ------------------------------------------------------------
-- 4. 销售管理
-- ------------------------------------------------------------

DROP TABLE IF EXISTS sal_order;
CREATE TABLE sal_order (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_no        VARCHAR(40)   NOT NULL COMMENT '销售出库单号',
  customer_id     BIGINT        NOT NULL COMMENT '客户ID',
  warehouse_id    BIGINT        NOT NULL COMMENT '出库仓库ID',
  order_date      DATE          NOT NULL COMMENT '单据业务日期',
  salesperson_id  BIGINT        DEFAULT NULL COMMENT '业务员ID',
  total_qty       DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '总数量',
  total_amount    DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '总金额',
  received_amount DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '已收金额',
  status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已出库 2已作废',
  remark          VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  audit_by        BIGINT        DEFAULT NULL COMMENT '审核人',
  audit_time      DATETIME      DEFAULT NULL COMMENT '审核时间',
  create_by       BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by       BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_customer_id (customer_id),
  KEY idx_warehouse_id (warehouse_id),
  KEY idx_order_date (order_date),
  KEY idx_status (status),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='销售出库单';

DROP TABLE IF EXISTS sal_order_item;
CREATE TABLE sal_order_item (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_id    BIGINT        NOT NULL COMMENT '销售出库单ID',
  product_id  BIGINT        NOT NULL COMMENT '商品ID',
  qty         DECIMAL(14,3) NOT NULL COMMENT '数量',
  price       DECIMAL(14,4) NOT NULL COMMENT '售价',
  amount      DECIMAL(16,2) NOT NULL COMMENT '金额',
  cost_price  DECIMAL(14,4) DEFAULT NULL COMMENT '出库成本价（审核时回填）',
  cost_amount DECIMAL(16,2) DEFAULT NULL COMMENT '出库成本金额（审核时回填）',
  remark      VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='销售出库单明细';

DROP TABLE IF EXISTS sal_return;
CREATE TABLE sal_return (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  return_no       VARCHAR(40)   NOT NULL COMMENT '销售退货单号',
  source_order_id BIGINT        NOT NULL COMMENT '原销售出库单ID',
  customer_id     BIGINT        NOT NULL COMMENT '客户ID',
  warehouse_id    BIGINT        NOT NULL COMMENT '退货入库仓库ID',
  return_date     DATE          NOT NULL COMMENT '退货业务日期',
  salesperson_id  BIGINT        DEFAULT NULL COMMENT '业务员ID',
  total_qty       DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '总数量',
  total_amount    DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '总金额',
  status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已退货 2已作废',
  remark          VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  audit_by        BIGINT        DEFAULT NULL COMMENT '审核人',
  audit_time      DATETIME      DEFAULT NULL COMMENT '审核时间',
  create_by       BIGINT        DEFAULT NULL COMMENT '创建人',
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by       BIGINT        DEFAULT NULL COMMENT '更新人',
  update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted         TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_return_no (return_no),
  KEY idx_source_order_id (source_order_id),
  KEY idx_customer_id (customer_id),
  KEY idx_return_date (return_date),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='销售退货单';

DROP TABLE IF EXISTS sal_return_item;
CREATE TABLE sal_return_item (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  return_id      BIGINT        NOT NULL COMMENT '销售退货单ID',
  source_item_id BIGINT        NOT NULL COMMENT '原销售出库单明细ID',
  product_id     BIGINT        NOT NULL COMMENT '商品ID',
  qty            DECIMAL(14,3) NOT NULL COMMENT '退货数量',
  price          DECIMAL(14,4) NOT NULL COMMENT '退货单价',
  amount         DECIMAL(16,2) NOT NULL COMMENT '退货金额',
  cost_price     DECIMAL(14,4) DEFAULT NULL COMMENT '入库成本价（审核时记录）',
  cost_amount    DECIMAL(16,2) DEFAULT NULL COMMENT '入库成本金额（审核时记录）',
  PRIMARY KEY (id),
  KEY idx_return_id (return_id),
  KEY idx_source_item_id (source_item_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='销售退货单明细';

-- ------------------------------------------------------------
-- 5. 财务管理
-- ------------------------------------------------------------

DROP TABLE IF EXISTS fin_payment;
CREATE TABLE fin_payment (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  payment_no      VARCHAR(40)   NOT NULL COMMENT '收付款单号',
  type            TINYINT       NOT NULL COMMENT '类型 1收款 2付款',
  source_order_id BIGINT        NOT NULL COMMENT '关联销售单/采购单ID',
  source_order_no VARCHAR(40)   NOT NULL COMMENT '关联单号',
  partner_id      BIGINT        NOT NULL COMMENT '往来单位ID（客户或供应商）',
  partner_name    VARCHAR(100)  NOT NULL COMMENT '往来单位名称',
  amount          DECIMAL(16,2) NOT NULL COMMENT '金额',
  pay_date        DATE          NOT NULL COMMENT '收付款日期',
  method          TINYINT       NOT NULL DEFAULT 1 COMMENT '方式 1现金 2银行转账 3微信 4支付宝 5其他',
  remark          VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  create_by       BIGINT        DEFAULT NULL COMMENT '登记人',
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登记时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_payment_no (payment_no),
  KEY idx_source_order (source_order_id),
  KEY idx_partner (partner_id),
  KEY idx_pay_date (pay_date),
  KEY idx_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收付款记录';

-- ------------------------------------------------------------
-- 6. 库存管理
-- ------------------------------------------------------------

DROP TABLE IF EXISTS inv_stock;
CREATE TABLE inv_stock (
  id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  warehouse_id BIGINT        NOT NULL COMMENT '仓库ID',
  product_id   BIGINT        NOT NULL COMMENT '商品ID',
  quantity     DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '库存数量',
  avg_cost     DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '移动加权平均成本',
  update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wh_product (warehouse_id, product_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存';

DROP TABLE IF EXISTS inv_flow;
CREATE TABLE inv_flow (
  id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  warehouse_id BIGINT        NOT NULL COMMENT '仓库ID',
  product_id   BIGINT        NOT NULL COMMENT '商品ID',
  biz_type     TINYINT       NOT NULL COMMENT '业务类型 1采购入库 2采购退货 3销售出库 4销售退货 5调拨出库 6调拨入库 7盘盈 8盘亏 9调整增 10调整减',
  biz_id       BIGINT        DEFAULT NULL COMMENT '来源单据ID',
  biz_no       VARCHAR(40)   DEFAULT NULL COMMENT '来源单号',
  biz_date     DATE          NOT NULL COMMENT '来源单据业务日期',
  direction    TINYINT       NOT NULL COMMENT '方向 1入库 -1出库',
  quantity     DECIMAL(14,3) NOT NULL COMMENT '变动数量（正数）',
  price        DECIMAL(14,4) NOT NULL COMMENT '单价/成本价',
  amount       DECIMAL(16,2) NOT NULL COMMENT '金额',
  before_qty   DECIMAL(14,3) NOT NULL COMMENT '变动前结存',
  after_qty    DECIMAL(14,3) NOT NULL COMMENT '变动后结存',
  oper_id      BIGINT        DEFAULT NULL COMMENT '经办人ID',
  oper_name    VARCHAR(50)   DEFAULT NULL COMMENT '经办人姓名',
  oper_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  remark       VARCHAR(255)  DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (id),
  KEY idx_product_time (product_id, oper_time),
  KEY idx_wh_time (warehouse_id, oper_time),
  KEY idx_biz (biz_type, biz_id),
  KEY idx_biz_date (biz_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存流水';

DROP TABLE IF EXISTS inv_adjust;
CREATE TABLE inv_adjust (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  adjust_no    VARCHAR(40)  NOT NULL COMMENT '调整单号',
  warehouse_id BIGINT       NOT NULL COMMENT '仓库ID',
  adjust_type  TINYINT      NOT NULL COMMENT '调整类型 1盘盈 2盘亏 3报损 4报溢 5其他',
  reason       VARCHAR(255) DEFAULT NULL COMMENT '调整原因',
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已生效 2已作废',
  remark       VARCHAR(255) DEFAULT NULL COMMENT '备注',
  audit_by     BIGINT       DEFAULT NULL COMMENT '审核人',
  audit_time   DATETIME     DEFAULT NULL COMMENT '审核时间',
  create_by    BIGINT       DEFAULT NULL COMMENT '创建人',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by    BIGINT       DEFAULT NULL COMMENT '更新人',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_adjust_no (adjust_no),
  KEY idx_warehouse_id (warehouse_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存调整单';

DROP TABLE IF EXISTS inv_adjust_item;
CREATE TABLE inv_adjust_item (
  id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  adjust_id  BIGINT        NOT NULL COMMENT '调整单ID',
  product_id BIGINT        NOT NULL COMMENT '商品ID',
  qty        DECIMAL(14,3) NOT NULL COMMENT '调整数量（带符号，正为增加负为减少）',
  price      DECIMAL(14,4) DEFAULT NULL COMMENT '成本单价（审核后回填/使用）',
  amount     DECIMAL(16,2) DEFAULT NULL COMMENT '金额（审核后回填）',
  PRIMARY KEY (id),
  KEY idx_adjust_id (adjust_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存调整单明细';

DROP TABLE IF EXISTS inv_check;
CREATE TABLE inv_check (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  check_no     VARCHAR(40)  NOT NULL COMMENT '盘点单号',
  warehouse_id BIGINT       NOT NULL COMMENT '仓库ID',
  check_date   DATE         NOT NULL COMMENT '盘点业务日期',
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已审核 2已作废（盘点单仅草稿可删除、已审核不可作废）',
  remark       VARCHAR(255) DEFAULT NULL COMMENT '备注',
  audit_by     BIGINT       DEFAULT NULL COMMENT '审核人',
  audit_time   DATETIME     DEFAULT NULL COMMENT '审核时间',
  create_by    BIGINT       DEFAULT NULL COMMENT '创建人',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by    BIGINT       DEFAULT NULL COMMENT '更新人',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_check_no (check_no),
  KEY idx_warehouse_status (warehouse_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存盘点单';

DROP TABLE IF EXISTS inv_check_item;
CREATE TABLE inv_check_item (
  id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  check_id   BIGINT        NOT NULL COMMENT '盘点单ID',
  product_id BIGINT        NOT NULL COMMENT '商品ID',
  book_qty   DECIMAL(14,3) NOT NULL DEFAULT 0 COMMENT '账面数量（创建快照；审核时按实时库存重算）',
  actual_qty DECIMAL(14,3) DEFAULT NULL COMMENT '实盘数量（空表示未盘）',
  diff_qty   DECIMAL(14,3) DEFAULT NULL COMMENT '差异数量 = 实盘 - 账面（审核时计算）',
  cost_price DECIMAL(14,4) DEFAULT NULL COMMENT '差异成本价（审核时回填）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_check_product (check_id, product_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存盘点单明细';

DROP TABLE IF EXISTS inv_transfer;
CREATE TABLE inv_transfer (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  transfer_no       VARCHAR(40)  NOT NULL COMMENT '调拨单号',
  from_warehouse_id BIGINT       NOT NULL COMMENT '调出仓库ID',
  to_warehouse_id   BIGINT       NOT NULL COMMENT '调入仓库ID',
  transfer_date     DATE         NOT NULL COMMENT '调拨业务日期',
  status            TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已生效 2已作废',
  remark            VARCHAR(255) DEFAULT NULL COMMENT '备注',
  audit_by          BIGINT       DEFAULT NULL COMMENT '审核人',
  audit_time        DATETIME     DEFAULT NULL COMMENT '审核时间',
  create_by         BIGINT       DEFAULT NULL COMMENT '创建人',
  create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by         BIGINT       DEFAULT NULL COMMENT '更新人',
  update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted           TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_transfer_no (transfer_no),
  KEY idx_from_wh (from_warehouse_id),
  KEY idx_to_wh (to_warehouse_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存调拨单';

DROP TABLE IF EXISTS inv_transfer_item;
CREATE TABLE inv_transfer_item (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  transfer_id BIGINT        NOT NULL COMMENT '调拨单ID',
  product_id  BIGINT        NOT NULL COMMENT '商品ID',
  qty         DECIMAL(14,3) NOT NULL COMMENT '调拨数量',
  cost_price  DECIMAL(14,4) DEFAULT NULL COMMENT '调拨成本价（审核时记录）',
  PRIMARY KEY (id),
  KEY idx_transfer_id (transfer_id),
  KEY idx_product_id (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存调拨单明细';
