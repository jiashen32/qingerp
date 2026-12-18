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
-- ============================================================
-- 轻舟进销存 LightERP - 演示数据
-- 由 scripts/gen_demo_data.py 生成，基准日期 2026-12-18（offset 0 = 今天）
-- 覆盖近 30 天：采购入库、销售出库、采购退货、销售退货、库存调整、盘点、调拨、收付款
-- 库存、流水、单据金额、成本、收付款严格按移动加权平均规则计算，彼此一致
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO bas_category (id, parent_id, name, sort, status, create_by, create_time, update_by, update_time) VALUES
(1, 0, '饮料酒水', 1, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(2, 0, '休闲零食', 2, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(3, 0, '粮油调味', 3, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(4, 0, '日用百货', 4, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(5, 0, '文具办公', 5, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(6, 0, '个护清洁', 6, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(7, 0, '乳品烘焙', 7, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(8, 0, '冷冻食品', 8, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00');

INSERT INTO bas_product (id, sku_no, name, category_id, spec, unit, barcode, purchase_price, sale_price, min_stock, max_stock, status, remark, create_by, create_time, update_by, update_time) VALUES
(1, 'P001', '农夫山泉饮用水', 1, '550ml*24瓶', '箱', '6900000000001', 22.0000, 28.0000, 20.000, 200.000, 1, '整箱装', 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(2, 'P002', '可口可乐', 1, '330ml*24罐', '箱', '6900000000002', 39.5000, 48.0000, 15.000, 150.000, 1, '整箱装', 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(3, 'P003', '康师傅冰红茶', 1, '500ml*15瓶', '箱', '6900000000003', 28.0000, 36.0000, 10.000, 100.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(4, 'P004', '乐事薯片原味', 2, '70g*20袋', '箱', '6900000000004', 60.0000, 78.0000, 10.000, 100.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(5, 'P005', '奥利奥夹心饼干', 2, '116g*24盒', '箱', '6900000000005', 80.0000, 102.0000, 8.000, 80.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(6, 'P006', '三只松鼠每日坚果', 2, '30袋', '箱', '6900000000006', 75.0000, 98.0000, 20.000, 80.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(7, 'P007', '金龙鱼调和油', 3, '5L', '桶', '6900000000007', 52.0000, 65.0000, 10.000, 40.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(8, 'P008', '海天酱油', 3, '1.9L', '瓶', '6900000000008', 14.0000, 19.5000, 30.000, 50.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(9, 'P009', '福临门东北大米', 3, '10kg', '袋', '6900000000009', 48.0000, 58.0000, 20.000, 100.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(10, 'P010', '超能洗衣液', 4, '3kg', '瓶', '6900000000010', 24.0000, 32.0000, 15.000, 100.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(11, 'P011', '维达抽纸', 4, '3层*24包', '箱', '6900000000011', 38.0000, 49.0000, 10.000, 80.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(12, 'P012', '得力中性笔', 5, '0.5mm*12支', '盒', '6900000000012', 9.6000, 14.0000, 80.000, 300.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(13, 'P013', '晨光笔记本', 5, 'A5*5本', '包', '6900000000013', 12.0000, 18.0000, 45.000, 200.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(14, 'P014', '舒肤佳香皂', 6, '115g*3块', '组', '6900000000014', 15.0000, 22.0000, 12.000, 80.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(15, 'P015', '飘柔洗发水', 6, '750ml', '瓶', '6900000000015', 32.0000, 42.0000, 10.000, 60.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(16, 'P016', '伊利纯牛奶', 7, '250ml*24盒', '箱', '6900000000016', 42.0000, 54.0000, 20.000, 120.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(17, 'P017', '蒙牛酸奶', 7, '200g*12盒', '箱', '6900000000017', 36.0000, 46.0000, 10.000, 80.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(18, 'P018', '面包新语吐司', 7, '400g', '袋', '6900000000018', 8.0000, 12.0000, 50.000, 300.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(19, 'P019', '思念速冻水饺', 8, '1kg', '袋', '6900000000019', 16.5000, 23.0000, 30.000, 150.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(20, 'P020', '湾仔码头汤圆', 8, '500g', '袋', '6900000000020', 18.0000, 25.0000, 70.000, 200.000, 1, NULL, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00');

INSERT INTO bas_customer (id, code, name, contact, phone, address, credit_limit, init_receivable, status, create_by, create_time, update_by, update_time) VALUES
(1, 'C001', '华润万家超市', '张经理', '13900000001', '广州市天河区体育西路 101 号', 50000.00, 1200.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(2, 'C002', '永辉超市', '李经理', '13900000002', '广州市越秀区中山五路 88 号', 30000.00, 0.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(3, 'C003', '美宜佳便利店', '王店长', '13900000003', '广州市海珠区江南大道 56 号', 10000.00, 300.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(4, 'C004', '家和餐饮管理有限公司', '赵总', '13900000004', '广州市番禺区市桥路 18 号', 20000.00, 0.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(5, 'C005', '宏达商贸批发部', '刘老板', '13900000005', '广州市白云区机场路 230 号', 40000.00, 500.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(6, 'C006', '校园超市', '陈老师', '13900000006', '广州市大学城贝岗路 9 号', 8000.00, 0.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00');

INSERT INTO bas_supplier (id, code, name, contact, phone, address, init_payable, status, create_by, create_time, update_by, update_time) VALUES
(1, 'S001', '广州盛达饮料贸易有限公司', '孙经理', '13700000001', '广州市黄埔区物流园 A 区 12 号', 800.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(2, 'S002', '东莞丰裕食品批发部', '周经理', '13700000002', '东莞市万江区食品城 33 号', 0.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(3, 'S003', '佛山粮油日化供应链', '吴经理', '13700000003', '佛山市南海区商贸城 5 栋', 400.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00'),
(4, 'S004', '深圳优选百货商贸', '郑经理', '13700000004', '深圳市龙岗区批发市场 8 号', 0.00, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00');

INSERT INTO bas_warehouse (id, code, name, manager, phone, address, is_default, status, create_by, create_time, update_by, update_time) VALUES
(2, 'WH002', '门店仓', '小仓', '13800000004', '中心门店后仓', 0, 1, 1, '2026-11-19 08:00:00', 1, '2026-11-19 08:00:00');

INSERT INTO pur_order (id, order_no, supplier_id, warehouse_id, order_date, handler_id, total_qty, total_amount, paid_amount, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'CG202611190001', 1, 1, '2026-11-19', 2, 1554.000, 36489.52, 25542.66, 1, '期初建账：主仓库首批采购入库', 2, '2026-11-19 10:00:00', 2, '2026-11-19 08:30:00', 2, '2026-11-19 10:00:00'),
(2, 'CG202611190002', 2, 2, '2026-11-19', 2, 670.000, 16397.65, 0.00, 1, '期初建账：门店仓首批铺货', 2, '2026-11-19 10:00:00', 2, '2026-11-19 08:30:00', 2, '2026-11-19 10:00:00'),
(3, 'CG202611190003', 3, 1, '2026-11-19', 2, 30.000, 791.00, 0.00, 0, '月度补货计划（草稿，未审核不影响库存）', NULL, NULL, 2, '2026-11-19 08:30:00', 2, '2026-11-19 08:30:00'),
(4, 'CG202611200001', 1, 1, '2026-11-20', 2, 190.000, 3420.00, 3420.00, 1, '日常补货采购', 2, '2026-11-20 10:00:00', 2, '2026-11-20 08:30:00', 2, '2026-11-20 10:00:00'),
(5, 'CG202611240001', 1, 1, '2026-11-24', 2, 77.000, 3255.52, 1627.76, 1, '日常补货采购', 2, '2026-11-24 10:00:00', 2, '2026-11-24 08:30:00', 2, '2026-11-24 10:00:00'),
(6, 'CG202611280001', 1, 1, '2026-11-28', 2, 91.000, 1070.16, 1070.16, 1, '日常补货采购', 2, '2026-11-28 10:00:00', 2, '2026-11-28 08:30:00', 2, '2026-11-28 10:00:00'),
(7, 'CG202612020001', 1, 1, '2026-12-02', 2, 62.000, 4755.00, 4755.00, 1, '日常补货采购', 2, '2026-12-02 10:00:00', 2, '2026-12-02 08:30:00', 2, '2026-12-02 10:00:00'),
(8, 'CG202612060001', 1, 1, '2026-12-06', 2, 28.000, 420.00, 0.00, 1, '日常补货采购', 2, '2026-12-06 10:00:00', 2, '2026-12-06 08:30:00', 2, '2026-12-06 10:00:00'),
(9, 'CG202612090001', 2, 1, '2026-12-09', 2, 129.000, 2887.42, 2887.42, 1, '日常补货采购', 2, '2026-12-09 10:00:00', 2, '2026-12-09 08:30:00', 2, '2026-12-09 10:00:00'),
(10, 'CG202612100001', 4, 1, '2026-12-10', 2, 6.000, 186.00, 0.00, 2, '供应商发错货（演示作废）', 2, '2026-12-10 10:00:00', 2, '2026-12-10 08:30:00', 2, '2026-12-10 10:00:00'),
(11, 'CG202612120001', 3, 1, '2026-12-12', 2, 23.000, 637.56, 0.00, 1, '日常补货采购', 2, '2026-12-12 10:00:00', 2, '2026-12-12 08:30:00', 2, '2026-12-12 10:00:00'),
(12, 'CG202612140001', 1, 1, '2026-12-14', 2, 102.000, 791.52, 0.00, 1, '日常补货采购', 2, '2026-12-14 10:00:00', 2, '2026-12-14 08:30:00', 2, '2026-12-14 10:00:00'),
(13, 'CG202612170001', 2, 1, '2026-12-17', 2, 24.000, 1248.00, 1248.00, 1, '日常补货采购', 2, '2026-12-17 10:00:00', 2, '2026-12-17 08:30:00', 2, '2026-12-17 10:00:00'),
(14, 'CG202612170002', 2, 1, '2026-12-17', 2, 10.000, 475.00, 0.00, 0, '补货计划（草稿）', NULL, NULL, 2, '2026-12-17 08:30:00', 2, '2026-12-17 08:30:00');

INSERT INTO pur_order_item (id, order_id, product_id, qty, price, amount) VALUES
(1, 1, 1, 120.000, 21.5600, 2587.20),
(2, 1, 2, 60.000, 39.5000, 2370.00),
(3, 1, 3, 40.000, 27.1600, 1086.40),
(4, 1, 4, 40.000, 60.6000, 2424.00),
(5, 1, 5, 30.000, 79.2000, 2376.00),
(6, 1, 6, 40.000, 73.5000, 2940.00),
(7, 1, 7, 30.000, 52.0000, 1560.00),
(8, 1, 8, 80.000, 13.5800, 1086.40),
(9, 1, 9, 60.000, 48.4800, 2908.80),
(10, 1, 10, 50.000, 23.7600, 1188.00),
(11, 1, 11, 30.000, 37.2400, 1117.20),
(12, 1, 12, 420.000, 9.6000, 4032.00),
(13, 1, 13, 100.000, 11.6400, 1164.00),
(14, 1, 14, 30.000, 15.1500, 454.50),
(15, 1, 15, 24.000, 31.6800, 760.32),
(16, 1, 16, 80.000, 41.1600, 3292.80),
(17, 1, 17, 40.000, 36.0000, 1440.00),
(18, 1, 18, 120.000, 7.7600, 931.20),
(19, 1, 19, 70.000, 16.6700, 1166.90),
(20, 1, 20, 90.000, 17.8200, 1603.80),
(21, 2, 1, 26.000, 21.7800, 566.28),
(22, 2, 2, 21.000, 39.1100, 821.31),
(23, 2, 3, 16.000, 27.7200, 443.52),
(24, 2, 4, 16.000, 59.4000, 950.40),
(25, 2, 5, 14.000, 79.2000, 1108.80),
(26, 2, 6, 26.000, 74.2500, 1930.50),
(27, 2, 7, 16.000, 51.4800, 823.68),
(28, 2, 8, 39.000, 13.8600, 540.54),
(29, 2, 9, 26.000, 47.5200, 1235.52),
(30, 2, 10, 21.000, 23.7600, 498.96),
(31, 2, 11, 16.000, 37.6200, 601.92),
(32, 2, 12, 104.000, 9.5000, 988.00),
(33, 2, 13, 58.000, 11.8800, 689.04),
(34, 2, 14, 18.000, 14.8500, 267.30),
(35, 2, 15, 16.000, 31.6800, 506.88),
(36, 2, 16, 26.000, 41.5800, 1081.08),
(37, 2, 17, 16.000, 35.6400, 570.24),
(38, 2, 18, 65.000, 7.9200, 514.80),
(39, 2, 19, 39.000, 16.3400, 637.26),
(40, 2, 20, 91.000, 17.8200, 1621.62),
(41, 3, 7, 10.000, 51.5000, 515.00),
(42, 3, 8, 20.000, 13.8000, 276.00),
(43, 4, 20, 190.000, 18.0000, 3420.00),
(44, 5, 9, 51.000, 47.5200, 2423.52),
(45, 5, 15, 26.000, 32.0000, 832.00),
(46, 6, 13, 91.000, 11.7600, 1070.16),
(47, 7, 5, 21.000, 80.0000, 1680.00),
(48, 7, 6, 41.000, 75.0000, 3075.00),
(49, 8, 14, 28.000, 15.0000, 420.00),
(50, 9, 10, 39.000, 23.2800, 907.92),
(51, 9, 11, 23.000, 38.0000, 874.00),
(52, 9, 19, 67.000, 16.5000, 1105.50),
(53, 10, 15, 6.000, 31.0000, 186.00),
(54, 11, 3, 23.000, 27.7200, 637.56),
(55, 12, 18, 102.000, 7.7600, 791.52),
(56, 13, 7, 24.000, 52.0000, 1248.00),
(57, 14, 9, 10.000, 47.5000, 475.00);

INSERT INTO pur_return (id, return_no, source_order_id, supplier_id, warehouse_id, return_date, handler_id, total_qty, total_amount, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'CT202612120001', 5, 1, 1, '2026-12-12', 2, 2.000, 95.04, 1, NULL, 2, '2026-12-12 10:30:00', 2, '2026-12-12 09:00:00', 2, '2026-12-12 10:30:00');

INSERT INTO pur_return_item (id, return_id, source_item_id, product_id, qty, price, amount, cost_price, cost_amount) VALUES
(1, 1, 44, 9, 2.000, 47.5200, 95.04, 47.8680, 95.74);

INSERT INTO sal_order (id, order_no, customer_id, warehouse_id, order_date, salesperson_id, total_qty, total_amount, received_amount, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'XS202611200001', 3, 1, '2026-11-20', 3, 20.000, 1400.64, 0.00, 1, NULL, 3, '2026-11-20 10:00:00', 3, '2026-11-20 08:30:00', 3, '2026-11-20 10:00:00'),
(2, 'XS202611200002', 2, 1, '2026-11-20', 3, 14.000, 484.80, 0.00, 1, NULL, 3, '2026-11-20 10:00:00', 3, '2026-11-20 08:30:00', 3, '2026-11-20 10:00:00'),
(3, 'XS202611210001', 4, 2, '2026-11-21', 3, 11.000, 306.75, 0.00, 1, NULL, 3, '2026-11-21 10:00:00', 3, '2026-11-21 08:30:00', 3, '2026-11-21 10:00:00'),
(4, 'XS202611210002', 4, 1, '2026-11-21', 3, 9.000, 495.90, 148.77, 1, NULL, 3, '2026-11-21 10:00:00', 3, '2026-11-21 08:30:00', 3, '2026-11-21 10:00:00'),
(5, 'XS202611220001', 4, 1, '2026-11-22', 3, 1.000, 58.00, 58.00, 1, NULL, 3, '2026-11-22 10:00:00', 3, '2026-11-22 08:30:00', 3, '2026-11-22 10:00:00'),
(6, 'XS202611220002', 4, 1, '2026-11-22', 3, 12.000, 594.96, 0.00, 1, NULL, 3, '2026-11-22 10:00:00', 3, '2026-11-22 08:30:00', 3, '2026-11-22 10:00:00'),
(7, 'XS202611230001', 5, 1, '2026-11-23', 3, 3.000, 201.08, 0.00, 1, NULL, 3, '2026-11-23 10:00:00', 3, '2026-11-23 08:30:00', 3, '2026-11-23 10:00:00'),
(8, 'XS202611230002', 3, 1, '2026-11-23', 3, 8.000, 288.00, 144.00, 1, NULL, 3, '2026-11-23 10:00:00', 3, '2026-11-23 08:30:00', 3, '2026-11-23 10:00:00'),
(9, 'XS202611240001', 2, 1, '2026-11-24', 3, 16.000, 575.64, 172.69, 1, NULL, 3, '2026-11-24 10:00:00', 3, '2026-11-24 08:30:00', 3, '2026-11-24 10:00:00'),
(10, 'XS202611250001', 3, 1, '2026-11-25', 3, 2.000, 130.00, 130.00, 1, NULL, 3, '2026-11-25 10:00:00', 3, '2026-11-25 08:30:00', 3, '2026-11-25 10:00:00'),
(11, 'XS202611250002', 1, 1, '2026-11-25', 3, 9.000, 486.00, 243.00, 1, NULL, 3, '2026-11-25 10:00:00', 3, '2026-11-25 08:30:00', 3, '2026-11-25 10:00:00'),
(12, 'XS202611250003', 5, 2, '2026-11-25', 3, 13.000, 546.56, 163.97, 1, NULL, 3, '2026-11-25 10:00:00', 3, '2026-11-25 08:30:00', 3, '2026-11-25 10:00:00'),
(13, 'XS202611260001', 5, 1, '2026-11-26', 3, 13.000, 381.50, 114.45, 1, NULL, 3, '2026-11-26 10:00:00', 3, '2026-11-26 08:30:00', 3, '2026-11-26 10:00:00'),
(14, 'XS202611270001', 3, 1, '2026-11-27', 3, 5.000, 199.50, 59.85, 1, NULL, 3, '2026-11-27 10:00:00', 3, '2026-11-27 08:30:00', 3, '2026-11-27 10:00:00'),
(15, 'XS202611270002', 5, 1, '2026-11-27', 3, 11.000, 765.60, 0.00, 1, NULL, 3, '2026-11-27 10:00:00', 3, '2026-11-27 08:30:00', 3, '2026-11-27 10:00:00'),
(16, 'XS202611270003', 3, 2, '2026-11-27', 3, 6.000, 241.08, 0.00, 1, NULL, 3, '2026-11-27 10:00:00', 3, '2026-11-27 08:30:00', 3, '2026-11-27 10:00:00'),
(17, 'XS202611280001', 1, 2, '2026-11-28', 3, 3.000, 94.08, 0.00, 1, NULL, 3, '2026-11-28 10:00:00', 3, '2026-11-28 08:30:00', 3, '2026-11-28 10:00:00'),
(18, 'XS202611280002', 4, 2, '2026-11-28', 3, 3.000, 306.00, 91.80, 1, NULL, 3, '2026-11-28 10:00:00', 3, '2026-11-28 08:30:00', 3, '2026-11-28 10:00:00'),
(19, 'XS202611280003', 6, 2, '2026-11-28', 3, 16.000, 268.00, 134.00, 1, NULL, 3, '2026-11-28 10:00:00', 3, '2026-11-28 08:30:00', 3, '2026-11-28 10:00:00'),
(20, 'XS202611290001', 2, 1, '2026-11-29', 3, 12.000, 400.00, 400.00, 1, NULL, 3, '2026-11-29 10:00:00', 3, '2026-11-29 08:30:00', 3, '2026-11-29 10:00:00'),
(21, 'XS202611290002', 2, 1, '2026-11-29', 3, 23.000, 1213.60, 606.80, 1, NULL, 3, '2026-11-29 10:00:00', 3, '2026-11-29 08:30:00', 3, '2026-11-29 10:00:00'),
(22, 'XS202611300001', 1, 1, '2026-11-30', 3, 30.000, 1065.28, 0.00, 1, NULL, 3, '2026-11-30 10:00:00', 3, '2026-11-30 08:30:00', 3, '2026-11-30 10:00:00'),
(23, 'XS202611300002', 4, 1, '2026-11-30', 3, 11.000, 264.95, 0.00, 1, NULL, 3, '2026-11-30 10:00:00', 3, '2026-11-30 08:30:00', 3, '2026-11-30 10:00:00'),
(24, 'XS202612010001', 3, 1, '2026-12-01', 3, 10.000, 477.10, 238.55, 1, NULL, 3, '2026-12-01 10:00:00', 3, '2026-12-01 08:30:00', 3, '2026-12-01 10:00:00'),
(25, 'XS202612010002', 5, 1, '2026-12-01', 3, 3.000, 306.00, 91.80, 1, NULL, 3, '2026-12-01 10:00:00', 3, '2026-12-01 08:30:00', 3, '2026-12-01 10:00:00'),
(26, 'XS202612010003', 6, 1, '2026-12-01', 3, 3.000, 134.90, 0.00, 1, NULL, 3, '2026-12-01 10:00:00', 3, '2026-12-01 08:30:00', 3, '2026-12-01 10:00:00'),
(27, 'XS202612020001', 3, 1, '2026-12-02', 3, 14.000, 653.10, 195.93, 1, NULL, 3, '2026-12-02 10:00:00', 3, '2026-12-02 08:30:00', 3, '2026-12-02 10:00:00'),
(28, 'XS202612030001', 1, 1, '2026-12-03', 3, 6.000, 276.00, 138.00, 1, NULL, 3, '2026-12-03 10:00:00', 3, '2026-12-03 08:30:00', 3, '2026-12-03 10:00:00'),
(29, 'XS202612040001', 6, 1, '2026-12-04', 3, 12.000, 693.60, 208.08, 1, NULL, 3, '2026-12-04 10:00:00', 3, '2026-12-04 08:30:00', 3, '2026-12-04 10:00:00'),
(30, 'XS202612040002', 4, 1, '2026-12-04', 3, 11.000, 336.08, 0.00, 1, NULL, 3, '2026-12-04 10:00:00', 3, '2026-12-04 08:30:00', 3, '2026-12-04 10:00:00'),
(31, 'XS202612050001', 3, 2, '2026-12-05', 3, 11.000, 859.28, 859.28, 1, NULL, 3, '2026-12-05 10:00:00', 3, '2026-12-05 08:30:00', 3, '2026-12-05 10:00:00'),
(32, 'XS202612060001', 3, 1, '2026-12-06', 3, 5.000, 404.00, 0.00, 2, '客户临时取消（演示作废）', 3, '2026-12-06 10:00:00', 3, '2026-12-06 08:30:00', 3, '2026-12-06 10:00:00'),
(33, 'XS202612060002', 5, 1, '2026-12-06', 3, 2.000, 156.00, 0.00, 1, NULL, 3, '2026-12-06 10:00:00', 3, '2026-12-06 08:30:00', 3, '2026-12-06 10:00:00'),
(34, 'XS202612060003', 5, 1, '2026-12-06', 3, 8.000, 329.00, 164.50, 1, NULL, 3, '2026-12-06 10:00:00', 3, '2026-12-06 08:30:00', 3, '2026-12-06 10:00:00'),
(35, 'XS202612060004', 1, 1, '2026-12-06', 3, 20.000, 1171.10, 1171.10, 1, NULL, 3, '2026-12-06 10:00:00', 3, '2026-12-06 08:30:00', 3, '2026-12-06 10:00:00'),
(36, 'XS202612070001', 5, 1, '2026-12-07', 3, 8.000, 200.00, 0.00, 1, NULL, 3, '2026-12-07 10:00:00', 3, '2026-12-07 08:30:00', 3, '2026-12-07 10:00:00'),
(37, 'XS202612080001', 6, 1, '2026-12-08', 3, 10.000, 293.60, 146.80, 1, NULL, 3, '2026-12-08 10:00:00', 3, '2026-12-08 08:30:00', 3, '2026-12-08 10:00:00'),
(38, 'XS202612080002', 2, 1, '2026-12-08', 3, 8.000, 196.00, 98.00, 1, NULL, 3, '2026-12-08 10:00:00', 3, '2026-12-08 08:30:00', 3, '2026-12-08 10:00:00'),
(39, 'XS202612090001', 5, 1, '2026-12-09', 3, 12.000, 336.00, 0.00, 1, NULL, 3, '2026-12-09 10:00:00', 3, '2026-12-09 08:30:00', 3, '2026-12-09 10:00:00'),
(40, 'XS202612100001', 3, 2, '2026-12-10', 3, 3.000, 66.00, 0.00, 1, NULL, 3, '2026-12-10 10:00:00', 3, '2026-12-10 08:30:00', 3, '2026-12-10 10:00:00'),
(41, 'XS202612110001', 3, 1, '2026-12-11', 3, 19.000, 551.00, 0.00, 1, NULL, 3, '2026-12-11 10:00:00', 3, '2026-12-11 08:30:00', 3, '2026-12-11 10:00:00'),
(42, 'XS202612120001', 5, 2, '2026-12-12', 3, 1.000, 65.00, 0.00, 1, NULL, 3, '2026-12-12 10:00:00', 3, '2026-12-12 08:30:00', 3, '2026-12-12 10:00:00'),
(43, 'XS202612120002', 4, 1, '2026-12-12', 3, 26.000, 1409.55, 1409.55, 1, NULL, 3, '2026-12-12 10:00:00', 3, '2026-12-12 08:30:00', 3, '2026-12-12 10:00:00'),
(44, 'XS202612120003', 1, 2, '2026-12-12', 3, 5.000, 182.80, 0.00, 1, NULL, 3, '2026-12-12 10:00:00', 3, '2026-12-12 08:30:00', 3, '2026-12-12 10:00:00'),
(45, 'XS202612130001', 1, 1, '2026-12-13', 3, 8.000, 115.90, 57.95, 1, NULL, 3, '2026-12-13 10:00:00', 3, '2026-12-13 08:30:00', 3, '2026-12-13 10:00:00'),
(46, 'XS202612130002', 2, 1, '2026-12-13', 3, 4.000, 48.00, 48.00, 1, NULL, 3, '2026-12-13 10:00:00', 3, '2026-12-13 08:30:00', 3, '2026-12-13 10:00:00'),
(47, 'XS202612140001', 1, 1, '2026-12-14', 3, 240.000, 9504.00, 9504.00, 1, '季节性清仓：尾货低价出货', 3, '2026-12-14 10:00:00', 3, '2026-12-14 08:30:00', 3, '2026-12-14 10:00:00'),
(48, 'XS202612140002', 2, 1, '2026-12-14', 3, 9.000, 153.90, 0.00, 1, NULL, 3, '2026-12-14 10:00:00', 3, '2026-12-14 08:30:00', 3, '2026-12-14 10:00:00'),
(49, 'XS202612150001', 1, 1, '2026-12-15', 3, 25.000, 1326.00, 0.00, 1, NULL, 3, '2026-12-15 10:00:00', 3, '2026-12-15 08:30:00', 3, '2026-12-15 10:00:00'),
(50, 'XS202612150002', 5, 1, '2026-12-15', 3, 21.000, 739.40, 369.70, 1, NULL, 3, '2026-12-15 10:00:00', 3, '2026-12-15 08:30:00', 3, '2026-12-15 10:00:00'),
(51, 'XS202612160001', 3, 1, '2026-12-16', 3, 5.000, 115.00, 34.50, 1, NULL, 3, '2026-12-16 10:00:00', 3, '2026-12-16 08:30:00', 3, '2026-12-16 10:00:00'),
(52, 'XS202612160002', 2, 1, '2026-12-16', 3, 14.000, 462.60, 138.78, 1, NULL, 3, '2026-12-16 10:00:00', 3, '2026-12-16 08:30:00', 3, '2026-12-16 10:00:00'),
(53, 'XS202612170001', 4, 2, '2026-12-17', 3, 5.000, 133.28, 0.00, 1, NULL, 3, '2026-12-17 10:00:00', 3, '2026-12-17 08:30:00', 3, '2026-12-17 10:00:00'),
(54, 'XS202612170002', 4, 2, '2026-12-17', 3, 2.000, 116.00, 34.80, 1, NULL, 3, '2026-12-17 10:00:00', 3, '2026-12-17 08:30:00', 3, '2026-12-17 10:00:00'),
(55, 'XS202612180001', 2, 1, '2026-12-18', 3, 7.000, 244.50, 122.25, 1, NULL, 3, '2026-12-18 10:00:00', 3, '2026-12-18 08:30:00', 3, '2026-12-18 10:00:00'),
(56, 'XS202612180002', 6, 1, '2026-12-18', 3, 21.000, 664.70, 332.35, 1, NULL, 3, '2026-12-18 10:00:00', 3, '2026-12-18 08:30:00', 3, '2026-12-18 10:00:00'),
(57, 'XS202612180003', 4, 1, '2026-12-18', 3, 5.000, 144.00, 0.00, 0, '门店订货（草稿，尚未审核）', NULL, NULL, 3, '2026-12-18 08:30:00', 3, '2026-12-18 08:30:00');

INSERT INTO sal_order_item (id, order_id, product_id, qty, price, amount, cost_price, cost_amount) VALUES
(1, 1, 15, 4.000, 41.1600, 164.64, 31.6800, 126.72),
(2, 1, 5, 7.000, 102.0000, 714.00, 79.2000, 554.40),
(3, 1, 9, 9.000, 58.0000, 522.00, 48.4800, 436.32),
(4, 2, 13, 8.000, 17.1000, 136.80, 11.6400, 93.12),
(5, 2, 9, 6.000, 58.0000, 348.00, 48.4800, 290.88),
(6, 3, 12, 7.000, 14.0000, 98.00, 9.5000, 66.50),
(7, 3, 11, 3.000, 49.0000, 147.00, 37.6200, 112.86),
(8, 3, 7, 1.000, 61.7500, 61.75, 51.4800, 51.48),
(9, 4, 9, 9.000, 55.1000, 495.90, 48.4800, 436.32),
(10, 5, 9, 1.000, 58.0000, 58.00, 48.4800, 48.48),
(11, 6, 9, 6.000, 58.0000, 348.00, 48.4800, 290.88),
(12, 6, 15, 6.000, 41.1600, 246.96, 31.6800, 190.08),
(13, 7, 17, 1.000, 45.0800, 45.08, 36.0000, 36.00),
(14, 7, 4, 2.000, 78.0000, 156.00, 60.6000, 121.20),
(15, 8, 3, 8.000, 36.0000, 288.00, 27.1600, 217.28),
(16, 9, 13, 3.000, 18.0000, 54.00, 11.6400, 34.92),
(17, 9, 3, 7.000, 34.2000, 239.40, 27.1600, 190.12),
(18, 9, 2, 6.000, 47.0400, 282.24, 39.5000, 237.00),
(19, 10, 7, 2.000, 65.0000, 130.00, 52.0000, 104.00),
(20, 11, 5, 1.000, 102.0000, 102.00, 79.2000, 79.20),
(21, 11, 2, 8.000, 48.0000, 384.00, 39.5000, 316.00),
(22, 12, 10, 5.000, 32.0000, 160.00, 23.7600, 118.80),
(23, 12, 19, 4.000, 22.5400, 90.16, 16.3400, 65.36),
(24, 12, 4, 4.000, 74.1000, 296.40, 59.4000, 237.60),
(25, 13, 20, 10.000, 23.7500, 237.50, 17.9421, 179.42),
(26, 13, 2, 3.000, 48.0000, 144.00, 39.5000, 118.50),
(27, 14, 15, 5.000, 39.9000, 199.50, 31.8880, 159.44),
(28, 15, 16, 7.000, 54.0000, 378.00, 41.1600, 288.12),
(29, 15, 5, 4.000, 96.9000, 387.60, 79.2000, 316.80),
(30, 16, 16, 3.000, 52.9200, 158.76, 41.5800, 124.74),
(31, 16, 1, 3.000, 27.4400, 82.32, 21.7800, 65.34),
(32, 17, 10, 3.000, 31.3600, 94.08, 23.7600, 71.28),
(33, 18, 5, 3.000, 102.0000, 306.00, 79.2000, 237.60),
(34, 19, 12, 12.000, 14.0000, 168.00, 9.5000, 114.00),
(35, 19, 20, 4.000, 25.0000, 100.00, 17.8200, 71.28),
(36, 20, 10, 8.000, 32.0000, 256.00, 23.7600, 190.08),
(37, 20, 3, 4.000, 36.0000, 144.00, 27.1600, 108.64),
(38, 21, 9, 9.000, 58.0000, 522.00, 47.8680, 430.81),
(39, 21, 10, 10.000, 30.4000, 304.00, 23.7600, 237.60),
(40, 21, 5, 4.000, 96.9000, 387.60, 79.2000, 316.80),
(41, 22, 16, 10.000, 54.0000, 540.00, 41.1600, 411.60),
(42, 22, 11, 8.000, 48.0200, 384.16, 37.2400, 297.92),
(43, 22, 18, 12.000, 11.7600, 141.12, 7.7600, 93.12),
(44, 23, 1, 4.000, 28.0000, 112.00, 21.5600, 86.24),
(45, 23, 19, 7.000, 21.8500, 152.95, 16.6700, 116.69),
(46, 24, 17, 3.000, 43.7000, 131.10, 36.0000, 108.00),
(47, 24, 16, 6.000, 54.0000, 324.00, 41.1600, 246.96),
(48, 24, 14, 1.000, 22.0000, 22.00, 15.1500, 15.15),
(49, 25, 5, 3.000, 102.0000, 306.00, 79.2000, 237.60),
(50, 26, 14, 2.000, 20.9000, 41.80, 15.1500, 30.30),
(51, 26, 6, 1.000, 93.1000, 93.10, 73.5000, 73.50),
(52, 27, 15, 7.000, 42.0000, 294.00, 31.8880, 223.22),
(53, 27, 16, 7.000, 51.3000, 359.10, 41.1600, 288.12),
(54, 28, 17, 6.000, 46.0000, 276.00, 36.0000, 216.00),
(55, 29, 7, 8.000, 63.7000, 509.60, 52.0000, 416.00),
(56, 29, 17, 4.000, 46.0000, 184.00, 36.0000, 144.00),
(57, 30, 15, 1.000, 41.1600, 41.16, 31.8880, 31.89),
(58, 30, 14, 7.000, 21.5600, 150.92, 15.1500, 106.05),
(59, 30, 2, 3.000, 48.0000, 144.00, 39.5000, 118.50),
(60, 31, 6, 7.000, 98.0000, 686.00, 74.2500, 519.75),
(61, 31, 17, 3.000, 46.0000, 138.00, 35.6400, 106.92),
(62, 31, 3, 1.000, 35.2800, 35.28, 27.7200, 27.72),
(63, 32, 5, 3.000, 102.0000, 306.00, 79.7250, 239.18),
(64, 32, 11, 2.000, 49.0000, 98.00, 37.2400, 74.48),
(65, 33, 4, 2.000, 78.0000, 156.00, 60.6000, 121.20),
(66, 34, 1, 3.000, 28.0000, 84.00, 21.5600, 64.68),
(67, 34, 11, 5.000, 49.0000, 245.00, 37.2400, 186.20),
(68, 35, 6, 10.000, 98.0000, 980.00, 74.2688, 742.69),
(69, 35, 8, 10.000, 19.1100, 191.10, 13.5800, 135.80),
(70, 36, 20, 8.000, 25.0000, 200.00, 17.9421, 143.54),
(71, 37, 2, 1.000, 45.6000, 45.60, 39.5000, 39.50),
(72, 37, 10, 5.000, 32.0000, 160.00, 23.7600, 118.80),
(73, 37, 14, 4.000, 22.0000, 88.00, 15.0625, 60.25),
(74, 38, 20, 8.000, 24.5000, 196.00, 17.9421, 143.54),
(75, 39, 1, 12.000, 28.0000, 336.00, 21.5600, 258.72),
(76, 40, 14, 3.000, 22.0000, 66.00, 14.8500, 44.55),
(77, 41, 3, 4.000, 34.2000, 136.80, 27.1600, 108.64),
(78, 41, 1, 11.000, 26.6000, 292.60, 21.5600, 237.16),
(79, 41, 10, 4.000, 30.4000, 121.60, 23.4480, 93.79),
(80, 42, 7, 1.000, 65.0000, 65.00, 51.4800, 51.48),
(81, 43, 3, 12.000, 36.0000, 432.00, 27.4820, 329.78),
(82, 43, 11, 7.000, 46.5500, 325.85, 37.6770, 263.74),
(83, 43, 6, 7.000, 93.1000, 651.70, 74.2688, 519.88),
(84, 44, 17, 1.000, 46.0000, 46.00, 35.6400, 35.64),
(85, 44, 3, 4.000, 34.2000, 136.80, 27.7200, 110.88),
(86, 45, 18, 6.000, 11.4000, 68.40, 7.7600, 46.56),
(87, 45, 20, 2.000, 23.7500, 47.50, 17.9421, 35.88),
(88, 46, 18, 4.000, 12.0000, 48.00, 7.7600, 31.04),
(89, 47, 6, 48.000, 98.0000, 4704.00, 74.2688, 3564.90),
(90, 47, 20, 192.000, 25.0000, 4800.00, 17.9421, 3444.88),
(91, 48, 13, 9.000, 17.1000, 153.90, 11.7007, 105.31),
(92, 49, 12, 9.000, 14.0000, 126.00, 9.6000, 86.40),
(93, 49, 5, 8.000, 102.0000, 816.00, 79.7252, 637.80),
(94, 49, 2, 8.000, 48.0000, 384.00, 39.5000, 316.00),
(95, 50, 3, 8.000, 36.0000, 288.00, 27.4820, 219.86),
(96, 50, 9, 5.000, 56.8400, 284.20, 47.8680, 239.34),
(97, 50, 14, 8.000, 20.9000, 167.20, 15.0625, 120.50),
(98, 51, 19, 5.000, 23.0000, 115.00, 16.5751, 82.88),
(99, 52, 14, 10.000, 21.5600, 215.60, 15.0625, 150.63),
(100, 52, 7, 4.000, 61.7500, 247.00, 52.0000, 208.00),
(101, 53, 11, 2.000, 49.0000, 98.00, 37.6200, 75.24),
(102, 53, 18, 3.000, 11.7600, 35.28, 7.9200, 23.76),
(103, 54, 9, 2.000, 58.0000, 116.00, 47.5200, 95.04),
(104, 55, 5, 1.000, 102.0000, 102.00, 79.7252, 79.73),
(105, 55, 20, 6.000, 23.7500, 142.50, 17.9421, 107.65),
(106, 56, 8, 10.000, 18.5300, 185.30, 13.5800, 135.80),
(107, 56, 15, 5.000, 41.1600, 205.80, 31.7266, 158.63),
(108, 56, 2, 6.000, 45.6000, 273.60, 39.5000, 237.00),
(109, 57, 16, 2.000, 54.0000, 108.00, NULL, NULL),
(110, 57, 18, 3.000, 12.0000, 36.00, NULL, NULL);

INSERT INTO sal_return (id, return_no, source_order_id, customer_id, warehouse_id, return_date, salesperson_id, total_qty, total_amount, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'XT202612090001', 16, 3, 2, '2026-12-09', 3, 1.000, 52.92, 1, NULL, 3, '2026-12-09 10:30:00', 3, '2026-12-09 09:00:00', 3, '2026-12-09 10:30:00');

INSERT INTO sal_return_item (id, return_id, source_item_id, product_id, qty, price, amount, cost_price, cost_amount) VALUES
(1, 1, 30, 16, 1.000, 52.9200, 52.92, 41.5800, 41.58);

INSERT INTO fin_payment (id, payment_no, type, source_order_id, source_order_no, partner_id, partner_name, amount, pay_date, method, remark, create_by, create_time) VALUES
(1, 'FK202611190001', 2, 1, 'CG202611190001', 1, '广州盛达饮料贸易有限公司', 25542.66, '2026-11-19', 2, '期初采购付款', 2, '2026-11-19 15:30:00'),
(2, 'FK202611200001', 2, 4, 'CG202611200001', 1, '广州盛达饮料贸易有限公司', 3420.00, '2026-11-20', 2, '采购付款', 2, '2026-11-20 15:30:00'),
(3, 'SK202611220001', 1, 4, 'XS202611210002', 4, '家和餐饮管理有限公司', 148.77, '2026-11-22', 2, '销售收款', 3, '2026-11-22 15:30:00'),
(4, 'SK202611230001', 1, 5, 'XS202611220001', 4, '家和餐饮管理有限公司', 58.00, '2026-11-23', 3, '销售收款', 3, '2026-11-23 15:30:00'),
(5, 'SK202611230002', 1, 8, 'XS202611230002', 3, '美宜佳便利店', 144.00, '2026-11-23', 2, '销售收款', 3, '2026-11-23 15:30:00'),
(6, 'FK202611240001', 2, 5, 'CG202611240001', 1, '广州盛达饮料贸易有限公司', 1627.76, '2026-11-24', 3, '采购付款', 2, '2026-11-24 15:30:00'),
(7, 'SK202611240001', 1, 9, 'XS202611240001', 2, '永辉超市', 172.69, '2026-11-24', 3, '销售收款', 3, '2026-11-24 15:30:00'),
(8, 'SK202611250001', 1, 10, 'XS202611250001', 3, '美宜佳便利店', 130.00, '2026-11-25', 1, '销售收款', 3, '2026-11-25 15:30:00'),
(9, 'SK202611260001', 1, 11, 'XS202611250002', 1, '华润万家超市', 243.00, '2026-11-26', 1, '销售收款', 3, '2026-11-26 15:30:00'),
(10, 'SK202611260002', 1, 12, 'XS202611250003', 5, '宏达商贸批发部', 163.97, '2026-11-26', 1, '销售收款', 3, '2026-11-26 15:30:00'),
(11, 'SK202611260003', 1, 13, 'XS202611260001', 5, '宏达商贸批发部', 114.45, '2026-11-26', 3, '销售收款', 3, '2026-11-26 15:30:00'),
(12, 'SK202611270001', 1, 14, 'XS202611270001', 3, '美宜佳便利店', 59.85, '2026-11-27', 1, '销售收款', 3, '2026-11-27 15:30:00'),
(13, 'FK202611280001', 2, 6, 'CG202611280001', 1, '广州盛达饮料贸易有限公司', 1070.16, '2026-11-28', 2, '采购付款', 2, '2026-11-28 15:30:00'),
(14, 'SK202611290001', 1, 18, 'XS202611280002', 4, '家和餐饮管理有限公司', 91.80, '2026-11-29', 3, '销售收款', 3, '2026-11-29 15:30:00'),
(15, 'SK202611290002', 1, 19, 'XS202611280003', 6, '校园超市', 134.00, '2026-11-29', 4, '销售收款', 3, '2026-11-29 15:30:00'),
(16, 'SK202611290003', 1, 20, 'XS202611290001', 2, '永辉超市', 400.00, '2026-11-29', 4, '销售收款', 3, '2026-11-29 15:30:00'),
(17, 'SK202611290004', 1, 21, 'XS202611290002', 2, '永辉超市', 606.80, '2026-11-29', 4, '销售收款', 3, '2026-11-29 15:30:00'),
(18, 'SK202612020001', 1, 24, 'XS202612010001', 3, '美宜佳便利店', 238.55, '2026-12-02', 3, '销售收款', 3, '2026-12-02 15:30:00'),
(19, 'SK202612020002', 1, 25, 'XS202612010002', 5, '宏达商贸批发部', 91.80, '2026-12-02', 1, '销售收款', 3, '2026-12-02 15:30:00'),
(20, 'FK202612020001', 2, 7, 'CG202612020001', 1, '广州盛达饮料贸易有限公司', 4755.00, '2026-12-02', 2, '采购付款', 2, '2026-12-02 15:30:00'),
(21, 'SK202612030001', 1, 27, 'XS202612020001', 3, '美宜佳便利店', 195.93, '2026-12-03', 2, '销售收款', 3, '2026-12-03 15:30:00'),
(22, 'SK202612030002', 1, 28, 'XS202612030001', 1, '华润万家超市', 138.00, '2026-12-03', 1, '销售收款', 3, '2026-12-03 15:30:00'),
(23, 'SK202612040001', 1, 29, 'XS202612040001', 6, '校园超市', 208.08, '2026-12-04', 3, '销售收款', 3, '2026-12-04 15:30:00'),
(24, 'SK202612060001', 1, 31, 'XS202612050001', 3, '美宜佳便利店', 859.28, '2026-12-06', 1, '销售收款', 3, '2026-12-06 15:30:00'),
(25, 'SK202612060002', 1, 34, 'XS202612060003', 5, '宏达商贸批发部', 164.50, '2026-12-06', 1, '销售收款', 3, '2026-12-06 15:30:00'),
(26, 'SK202612060003', 1, 35, 'XS202612060004', 1, '华润万家超市', 1171.10, '2026-12-06', 1, '销售收款', 3, '2026-12-06 15:30:00'),
(27, 'SK202612080001', 1, 37, 'XS202612080001', 6, '校园超市', 146.80, '2026-12-08', 1, '销售收款', 3, '2026-12-08 15:30:00'),
(28, 'SK202612080002', 1, 38, 'XS202612080002', 2, '永辉超市', 98.00, '2026-12-08', 3, '销售收款', 3, '2026-12-08 15:30:00'),
(29, 'FK202612090001', 2, 9, 'CG202612090001', 2, '东莞丰裕食品批发部', 2887.42, '2026-12-09', 2, '采购付款', 2, '2026-12-09 15:30:00'),
(30, 'SK202612130001', 1, 43, 'XS202612120002', 4, '家和餐饮管理有限公司', 1409.55, '2026-12-13', 2, '销售收款', 3, '2026-12-13 15:30:00'),
(31, 'SK202612140001', 1, 45, 'XS202612130001', 1, '华润万家超市', 57.95, '2026-12-14', 2, '销售收款', 3, '2026-12-14 15:30:00'),
(32, 'SK202612130002', 1, 46, 'XS202612130002', 2, '永辉超市', 48.00, '2026-12-13', 1, '销售收款', 3, '2026-12-13 15:30:00'),
(33, 'SK202612140002', 1, 47, 'XS202612140001', 1, '华润万家超市', 9504.00, '2026-12-14', 3, '销售收款', 3, '2026-12-14 15:30:00'),
(34, 'SK202612160001', 1, 50, 'XS202612150002', 5, '宏达商贸批发部', 369.70, '2026-12-16', 3, '销售收款', 3, '2026-12-16 15:30:00'),
(35, 'SK202612170001', 1, 51, 'XS202612160001', 3, '美宜佳便利店', 34.50, '2026-12-17', 3, '销售收款', 3, '2026-12-17 15:30:00'),
(36, 'SK202612160002', 1, 52, 'XS202612160002', 2, '永辉超市', 138.78, '2026-12-16', 3, '销售收款', 3, '2026-12-16 15:30:00'),
(37, 'FK202612170001', 2, 13, 'CG202612170001', 2, '东莞丰裕食品批发部', 1248.00, '2026-12-17', 2, '采购付款', 2, '2026-12-17 15:30:00'),
(38, 'SK202612170002', 1, 54, 'XS202612170002', 4, '家和餐饮管理有限公司', 34.80, '2026-12-17', 4, '销售收款', 3, '2026-12-17 15:30:00'),
(39, 'SK202612180001', 1, 55, 'XS202612180001', 2, '永辉超市', 122.25, '2026-12-18', 3, '销售收款', 3, '2026-12-18 15:30:00'),
(40, 'SK202612180002', 1, 56, 'XS202612180002', 6, '校园超市', 332.35, '2026-12-18', 1, '销售收款', 3, '2026-12-18 15:30:00');

INSERT INTO inv_adjust (id, adjust_no, warehouse_id, adjust_type, reason, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'TZ202612120001', 1, 3, '仓库搬运破损报废', 1, NULL, 4, '2026-12-12 11:00:00', 4, '2026-12-12 09:30:00', 4, '2026-12-12 11:00:00'),
(2, 'TZ202612130001', 1, 1, '货架清点盘盈', 1, NULL, 4, '2026-12-13 11:00:00', 4, '2026-12-13 09:30:00', 4, '2026-12-13 11:00:00'),
(3, 'TZ202612150001', 1, 5, '样品领用', 2, NULL, 4, '2026-12-15 11:00:00', 4, '2026-12-15 09:30:00', 4, '2026-12-15 11:00:00');

INSERT INTO inv_adjust_item (id, adjust_id, product_id, qty, price, amount) VALUES
(1, 1, 14, -2.000, 15.0625, 30.13),
(2, 2, 13, 5.000, 11.7007, 58.50),
(3, 3, 15, -1.000, 31.7265, 31.73);

INSERT INTO inv_check (id, check_no, warehouse_id, check_date, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'PD202612150001', 2, '2026-12-15', 1, '门店仓月度盘点', 4, '2026-12-15 17:00:00', 4, '2026-12-15 09:20:00', 4, '2026-12-15 17:00:00'),
(2, 'PD202612170001', 1, '2026-12-17', 0, '主仓库月度盘点（盘点中）', NULL, NULL, 4, '2026-12-17 09:20:00', 4, '2026-12-17 09:20:00');

INSERT INTO inv_check_item (id, check_id, product_id, book_qty, actual_qty, diff_qty, cost_price) VALUES
(1, 1, 1, 33.000, 34.000, 1.000, 21.7133),
(2, 1, 2, 21.000, 20.000, -1.000, 39.1100),
(3, 1, 3, 11.000, 11.000, 0.000, NULL),
(4, 1, 4, 12.000, 12.000, 0.000, NULL),
(5, 1, 5, 11.000, 11.000, 0.000, NULL),
(6, 1, 6, 19.000, 19.000, 0.000, NULL),
(7, 1, 7, 14.000, 14.000, 0.000, NULL),
(8, 1, 8, 39.000, 39.000, 0.000, NULL),
(9, 1, 9, 26.000, 26.000, 0.000, NULL),
(10, 1, 10, 19.000, 19.000, 0.000, NULL),
(11, 1, 11, 13.000, 13.000, 0.000, NULL),
(12, 1, 12, 85.000, 85.000, 0.000, NULL),
(13, 1, 13, 58.000, 58.000, 0.000, NULL),
(14, 1, 14, 15.000, 15.000, 0.000, NULL),
(15, 1, 15, 16.000, 16.000, 0.000, NULL),
(16, 1, 16, 24.000, 24.000, 0.000, NULL),
(17, 1, 17, 12.000, 12.000, 0.000, NULL),
(18, 1, 18, 65.000, 65.000, 0.000, NULL),
(19, 1, 19, 45.000, 45.000, 0.000, NULL),
(20, 1, 20, 87.000, 87.000, 0.000, NULL),
(21, 2, 1, 80.000, NULL, NULL, NULL),
(22, 2, 2, 31.000, NULL, NULL, NULL),
(23, 2, 3, 20.000, NULL, NULL, NULL),
(24, 2, 4, 36.000, NULL, NULL, NULL),
(25, 2, 5, 24.000, NULL, NULL, NULL),
(26, 2, 6, 15.000, NULL, NULL, NULL),
(27, 2, 7, 40.000, NULL, NULL, NULL),
(28, 2, 8, 70.000, NULL, NULL, NULL),
(29, 2, 9, 64.000, NULL, NULL, NULL),
(30, 2, 10, 56.000, NULL, NULL, NULL),
(31, 2, 11, 33.000, NULL, NULL, NULL),
(32, 2, 12, 411.000, NULL, NULL, NULL),
(33, 2, 13, 176.000, NULL, NULL, NULL),
(34, 2, 14, 24.000, NULL, NULL, NULL),
(35, 2, 15, 27.000, NULL, NULL, NULL),
(36, 2, 16, 50.000, NULL, NULL, NULL),
(37, 2, 17, 26.000, NULL, NULL, NULL),
(38, 2, 18, 200.000, NULL, NULL, NULL),
(39, 2, 19, 115.000, NULL, NULL, NULL),
(40, 2, 20, 60.000, NULL, NULL, NULL);

INSERT INTO inv_transfer (id, transfer_no, from_warehouse_id, to_warehouse_id, transfer_date, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time) VALUES
(1, 'DB202612040001', 1, 2, '2026-12-04', 2, '门店调拨（随后作废）', 4, '2026-12-04 11:00:00', 4, '2026-12-04 09:40:00', 4, '2026-12-04 11:00:00'),
(2, 'DB202612080001', 1, 2, '2026-12-08', 1, '门店补货调拨', 4, '2026-12-08 11:00:00', 4, '2026-12-08 09:40:00', 4, '2026-12-08 11:00:00'),
(3, 'DB202612140001', 1, 2, '2026-12-14', 0, '待审核调拨（草稿）', NULL, NULL, 4, '2026-12-14 09:40:00', 4, '2026-12-14 09:40:00');

INSERT INTO inv_transfer_item (id, transfer_id, product_id, qty, cost_price) VALUES
(1, 1, 4, 4.000, 60.6000),
(2, 2, 1, 10.000, 21.5600),
(3, 2, 10, 6.000, 23.7600),
(4, 2, 19, 10.000, 16.6700),
(5, 3, 3, 5.000, NULL);

INSERT INTO inv_flow (id, warehouse_id, product_id, biz_type, biz_id, biz_no, biz_date, direction, quantity, price, amount, before_qty, after_qty, oper_id, oper_name, oper_time, remark) VALUES
(1, 1, 1, 1, 1, 'CG202611190001', '2026-11-19', 1, 120.000, 21.5600, 2587.20, 0.000, 120.000, 2, '采购员小采', '2026-11-19 10:15:00', '采购入库'),
(2, 1, 2, 1, 1, 'CG202611190001', '2026-11-19', 1, 60.000, 39.5000, 2370.00, 0.000, 60.000, 2, '采购员小采', '2026-11-19 10:16:00', '采购入库'),
(3, 1, 3, 1, 1, 'CG202611190001', '2026-11-19', 1, 40.000, 27.1600, 1086.40, 0.000, 40.000, 2, '采购员小采', '2026-11-19 10:17:00', '采购入库'),
(4, 1, 4, 1, 1, 'CG202611190001', '2026-11-19', 1, 40.000, 60.6000, 2424.00, 0.000, 40.000, 2, '采购员小采', '2026-11-19 10:18:00', '采购入库'),
(5, 1, 5, 1, 1, 'CG202611190001', '2026-11-19', 1, 30.000, 79.2000, 2376.00, 0.000, 30.000, 2, '采购员小采', '2026-11-19 10:19:00', '采购入库'),
(6, 1, 6, 1, 1, 'CG202611190001', '2026-11-19', 1, 40.000, 73.5000, 2940.00, 0.000, 40.000, 2, '采购员小采', '2026-11-19 10:20:00', '采购入库'),
(7, 1, 7, 1, 1, 'CG202611190001', '2026-11-19', 1, 30.000, 52.0000, 1560.00, 0.000, 30.000, 2, '采购员小采', '2026-11-19 10:21:00', '采购入库'),
(8, 1, 8, 1, 1, 'CG202611190001', '2026-11-19', 1, 80.000, 13.5800, 1086.40, 0.000, 80.000, 2, '采购员小采', '2026-11-19 10:22:00', '采购入库'),
(9, 1, 9, 1, 1, 'CG202611190001', '2026-11-19', 1, 60.000, 48.4800, 2908.80, 0.000, 60.000, 2, '采购员小采', '2026-11-19 10:23:00', '采购入库'),
(10, 1, 10, 1, 1, 'CG202611190001', '2026-11-19', 1, 50.000, 23.7600, 1188.00, 0.000, 50.000, 2, '采购员小采', '2026-11-19 10:24:00', '采购入库'),
(11, 1, 11, 1, 1, 'CG202611190001', '2026-11-19', 1, 30.000, 37.2400, 1117.20, 0.000, 30.000, 2, '采购员小采', '2026-11-19 10:25:00', '采购入库'),
(12, 1, 12, 1, 1, 'CG202611190001', '2026-11-19', 1, 420.000, 9.6000, 4032.00, 0.000, 420.000, 2, '采购员小采', '2026-11-19 10:26:00', '采购入库'),
(13, 1, 13, 1, 1, 'CG202611190001', '2026-11-19', 1, 100.000, 11.6400, 1164.00, 0.000, 100.000, 2, '采购员小采', '2026-11-19 10:27:00', '采购入库'),
(14, 1, 14, 1, 1, 'CG202611190001', '2026-11-19', 1, 30.000, 15.1500, 454.50, 0.000, 30.000, 2, '采购员小采', '2026-11-19 10:28:00', '采购入库'),
(15, 1, 15, 1, 1, 'CG202611190001', '2026-11-19', 1, 24.000, 31.6800, 760.32, 0.000, 24.000, 2, '采购员小采', '2026-11-19 10:29:00', '采购入库'),
(16, 1, 16, 1, 1, 'CG202611190001', '2026-11-19', 1, 80.000, 41.1600, 3292.80, 0.000, 80.000, 2, '采购员小采', '2026-11-19 10:30:00', '采购入库'),
(17, 1, 17, 1, 1, 'CG202611190001', '2026-11-19', 1, 40.000, 36.0000, 1440.00, 0.000, 40.000, 2, '采购员小采', '2026-11-19 10:31:00', '采购入库'),
(18, 1, 18, 1, 1, 'CG202611190001', '2026-11-19', 1, 120.000, 7.7600, 931.20, 0.000, 120.000, 2, '采购员小采', '2026-11-19 10:32:00', '采购入库'),
(19, 1, 19, 1, 1, 'CG202611190001', '2026-11-19', 1, 70.000, 16.6700, 1166.90, 0.000, 70.000, 2, '采购员小采', '2026-11-19 10:33:00', '采购入库'),
(20, 1, 20, 1, 1, 'CG202611190001', '2026-11-19', 1, 90.000, 17.8200, 1603.80, 0.000, 90.000, 2, '采购员小采', '2026-11-19 10:34:00', '采购入库'),
(21, 2, 1, 1, 2, 'CG202611190002', '2026-11-19', 1, 26.000, 21.7800, 566.28, 0.000, 26.000, 2, '采购员小采', '2026-11-19 10:35:00', '采购入库'),
(22, 2, 2, 1, 2, 'CG202611190002', '2026-11-19', 1, 21.000, 39.1100, 821.31, 0.000, 21.000, 2, '采购员小采', '2026-11-19 10:36:00', '采购入库'),
(23, 2, 3, 1, 2, 'CG202611190002', '2026-11-19', 1, 16.000, 27.7200, 443.52, 0.000, 16.000, 2, '采购员小采', '2026-11-19 10:37:00', '采购入库'),
(24, 2, 4, 1, 2, 'CG202611190002', '2026-11-19', 1, 16.000, 59.4000, 950.40, 0.000, 16.000, 2, '采购员小采', '2026-11-19 10:38:00', '采购入库'),
(25, 2, 5, 1, 2, 'CG202611190002', '2026-11-19', 1, 14.000, 79.2000, 1108.80, 0.000, 14.000, 2, '采购员小采', '2026-11-19 10:39:00', '采购入库'),
(26, 2, 6, 1, 2, 'CG202611190002', '2026-11-19', 1, 26.000, 74.2500, 1930.50, 0.000, 26.000, 2, '采购员小采', '2026-11-19 10:40:00', '采购入库'),
(27, 2, 7, 1, 2, 'CG202611190002', '2026-11-19', 1, 16.000, 51.4800, 823.68, 0.000, 16.000, 2, '采购员小采', '2026-11-19 10:41:00', '采购入库'),
(28, 2, 8, 1, 2, 'CG202611190002', '2026-11-19', 1, 39.000, 13.8600, 540.54, 0.000, 39.000, 2, '采购员小采', '2026-11-19 10:42:00', '采购入库'),
(29, 2, 9, 1, 2, 'CG202611190002', '2026-11-19', 1, 26.000, 47.5200, 1235.52, 0.000, 26.000, 2, '采购员小采', '2026-11-19 10:43:00', '采购入库'),
(30, 2, 10, 1, 2, 'CG202611190002', '2026-11-19', 1, 21.000, 23.7600, 498.96, 0.000, 21.000, 2, '采购员小采', '2026-11-19 10:44:00', '采购入库'),
(31, 2, 11, 1, 2, 'CG202611190002', '2026-11-19', 1, 16.000, 37.6200, 601.92, 0.000, 16.000, 2, '采购员小采', '2026-11-19 10:45:00', '采购入库'),
(32, 2, 12, 1, 2, 'CG202611190002', '2026-11-19', 1, 104.000, 9.5000, 988.00, 0.000, 104.000, 2, '采购员小采', '2026-11-19 10:46:00', '采购入库'),
(33, 2, 13, 1, 2, 'CG202611190002', '2026-11-19', 1, 58.000, 11.8800, 689.04, 0.000, 58.000, 2, '采购员小采', '2026-11-19 10:47:00', '采购入库'),
(34, 2, 14, 1, 2, 'CG202611190002', '2026-11-19', 1, 18.000, 14.8500, 267.30, 0.000, 18.000, 2, '采购员小采', '2026-11-19 10:48:00', '采购入库'),
(35, 2, 15, 1, 2, 'CG202611190002', '2026-11-19', 1, 16.000, 31.6800, 506.88, 0.000, 16.000, 2, '采购员小采', '2026-11-19 10:49:00', '采购入库'),
(36, 2, 16, 1, 2, 'CG202611190002', '2026-11-19', 1, 26.000, 41.5800, 1081.08, 0.000, 26.000, 2, '采购员小采', '2026-11-19 10:50:00', '采购入库'),
(37, 2, 17, 1, 2, 'CG202611190002', '2026-11-19', 1, 16.000, 35.6400, 570.24, 0.000, 16.000, 2, '采购员小采', '2026-11-19 10:51:00', '采购入库'),
(38, 2, 18, 1, 2, 'CG202611190002', '2026-11-19', 1, 65.000, 7.9200, 514.80, 0.000, 65.000, 2, '采购员小采', '2026-11-19 10:52:00', '采购入库'),
(39, 2, 19, 1, 2, 'CG202611190002', '2026-11-19', 1, 39.000, 16.3400, 637.26, 0.000, 39.000, 2, '采购员小采', '2026-11-19 10:53:00', '采购入库'),
(40, 2, 20, 1, 2, 'CG202611190002', '2026-11-19', 1, 91.000, 17.8200, 1621.62, 0.000, 91.000, 2, '采购员小采', '2026-11-19 10:54:00', '采购入库'),
(41, 1, 20, 1, 4, 'CG202611200001', '2026-11-20', 1, 190.000, 18.0000, 3420.00, 90.000, 280.000, 2, '采购员小采', '2026-11-20 10:15:00', '采购入库'),
(42, 1, 5, 3, 1, 'XS202611200001', '2026-11-20', -1, 7.000, 79.2000, 554.40, 30.000, 23.000, 3, '销售员小销', '2026-11-20 10:16:00', '销售出库'),
(43, 1, 9, 3, 1, 'XS202611200001', '2026-11-20', -1, 9.000, 48.4800, 436.32, 60.000, 51.000, 3, '销售员小销', '2026-11-20 10:17:00', '销售出库'),
(44, 1, 15, 3, 1, 'XS202611200001', '2026-11-20', -1, 4.000, 31.6800, 126.72, 24.000, 20.000, 3, '销售员小销', '2026-11-20 10:18:00', '销售出库'),
(45, 1, 9, 3, 2, 'XS202611200002', '2026-11-20', -1, 6.000, 48.4800, 290.88, 51.000, 45.000, 3, '销售员小销', '2026-11-20 10:19:00', '销售出库'),
(46, 1, 13, 3, 2, 'XS202611200002', '2026-11-20', -1, 8.000, 11.6400, 93.12, 100.000, 92.000, 3, '销售员小销', '2026-11-20 10:20:00', '销售出库'),
(47, 2, 7, 3, 3, 'XS202611210001', '2026-11-21', -1, 1.000, 51.4800, 51.48, 16.000, 15.000, 3, '销售员小销', '2026-11-21 10:15:00', '销售出库'),
(48, 2, 11, 3, 3, 'XS202611210001', '2026-11-21', -1, 3.000, 37.6200, 112.86, 16.000, 13.000, 3, '销售员小销', '2026-11-21 10:16:00', '销售出库'),
(49, 2, 12, 3, 3, 'XS202611210001', '2026-11-21', -1, 7.000, 9.5000, 66.50, 104.000, 97.000, 3, '销售员小销', '2026-11-21 10:17:00', '销售出库'),
(50, 1, 9, 3, 4, 'XS202611210002', '2026-11-21', -1, 9.000, 48.4800, 436.32, 45.000, 36.000, 3, '销售员小销', '2026-11-21 10:18:00', '销售出库'),
(51, 1, 9, 3, 5, 'XS202611220001', '2026-11-22', -1, 1.000, 48.4800, 48.48, 36.000, 35.000, 3, '销售员小销', '2026-11-22 10:15:00', '销售出库'),
(52, 1, 9, 3, 6, 'XS202611220002', '2026-11-22', -1, 6.000, 48.4800, 290.88, 35.000, 29.000, 3, '销售员小销', '2026-11-22 10:16:00', '销售出库'),
(53, 1, 15, 3, 6, 'XS202611220002', '2026-11-22', -1, 6.000, 31.6800, 190.08, 20.000, 14.000, 3, '销售员小销', '2026-11-22 10:17:00', '销售出库'),
(54, 1, 4, 3, 7, 'XS202611230001', '2026-11-23', -1, 2.000, 60.6000, 121.20, 40.000, 38.000, 3, '销售员小销', '2026-11-23 10:15:00', '销售出库'),
(55, 1, 17, 3, 7, 'XS202611230001', '2026-11-23', -1, 1.000, 36.0000, 36.00, 40.000, 39.000, 3, '销售员小销', '2026-11-23 10:16:00', '销售出库'),
(56, 1, 3, 3, 8, 'XS202611230002', '2026-11-23', -1, 8.000, 27.1600, 217.28, 40.000, 32.000, 3, '销售员小销', '2026-11-23 10:17:00', '销售出库'),
(57, 1, 9, 1, 5, 'CG202611240001', '2026-11-24', 1, 51.000, 47.5200, 2423.52, 29.000, 80.000, 2, '采购员小采', '2026-11-24 10:15:00', '采购入库'),
(58, 1, 15, 1, 5, 'CG202611240001', '2026-11-24', 1, 26.000, 32.0000, 832.00, 14.000, 40.000, 2, '采购员小采', '2026-11-24 10:16:00', '采购入库'),
(59, 1, 2, 3, 9, 'XS202611240001', '2026-11-24', -1, 6.000, 39.5000, 237.00, 60.000, 54.000, 3, '销售员小销', '2026-11-24 10:17:00', '销售出库'),
(60, 1, 3, 3, 9, 'XS202611240001', '2026-11-24', -1, 7.000, 27.1600, 190.12, 32.000, 25.000, 3, '销售员小销', '2026-11-24 10:18:00', '销售出库'),
(61, 1, 13, 3, 9, 'XS202611240001', '2026-11-24', -1, 3.000, 11.6400, 34.92, 92.000, 89.000, 3, '销售员小销', '2026-11-24 10:19:00', '销售出库'),
(62, 1, 7, 3, 10, 'XS202611250001', '2026-11-25', -1, 2.000, 52.0000, 104.00, 30.000, 28.000, 3, '销售员小销', '2026-11-25 10:15:00', '销售出库'),
(63, 1, 2, 3, 11, 'XS202611250002', '2026-11-25', -1, 8.000, 39.5000, 316.00, 54.000, 46.000, 3, '销售员小销', '2026-11-25 10:16:00', '销售出库'),
(64, 1, 5, 3, 11, 'XS202611250002', '2026-11-25', -1, 1.000, 79.2000, 79.20, 23.000, 22.000, 3, '销售员小销', '2026-11-25 10:17:00', '销售出库'),
(65, 2, 4, 3, 12, 'XS202611250003', '2026-11-25', -1, 4.000, 59.4000, 237.60, 16.000, 12.000, 3, '销售员小销', '2026-11-25 10:18:00', '销售出库'),
(66, 2, 10, 3, 12, 'XS202611250003', '2026-11-25', -1, 5.000, 23.7600, 118.80, 21.000, 16.000, 3, '销售员小销', '2026-11-25 10:19:00', '销售出库'),
(67, 2, 19, 3, 12, 'XS202611250003', '2026-11-25', -1, 4.000, 16.3400, 65.36, 39.000, 35.000, 3, '销售员小销', '2026-11-25 10:20:00', '销售出库'),
(68, 1, 2, 3, 13, 'XS202611260001', '2026-11-26', -1, 3.000, 39.5000, 118.50, 46.000, 43.000, 3, '销售员小销', '2026-11-26 10:15:00', '销售出库'),
(69, 1, 20, 3, 13, 'XS202611260001', '2026-11-26', -1, 10.000, 17.9421, 179.42, 280.000, 270.000, 3, '销售员小销', '2026-11-26 10:16:00', '销售出库'),
(70, 1, 15, 3, 14, 'XS202611270001', '2026-11-27', -1, 5.000, 31.8880, 159.44, 40.000, 35.000, 3, '销售员小销', '2026-11-27 10:15:00', '销售出库'),
(71, 1, 5, 3, 15, 'XS202611270002', '2026-11-27', -1, 4.000, 79.2000, 316.80, 22.000, 18.000, 3, '销售员小销', '2026-11-27 10:16:00', '销售出库'),
(72, 1, 16, 3, 15, 'XS202611270002', '2026-11-27', -1, 7.000, 41.1600, 288.12, 80.000, 73.000, 3, '销售员小销', '2026-11-27 10:17:00', '销售出库'),
(73, 2, 1, 3, 16, 'XS202611270003', '2026-11-27', -1, 3.000, 21.7800, 65.34, 26.000, 23.000, 3, '销售员小销', '2026-11-27 10:18:00', '销售出库'),
(74, 2, 16, 3, 16, 'XS202611270003', '2026-11-27', -1, 3.000, 41.5800, 124.74, 26.000, 23.000, 3, '销售员小销', '2026-11-27 10:19:00', '销售出库'),
(75, 1, 13, 1, 6, 'CG202611280001', '2026-11-28', 1, 91.000, 11.7600, 1070.16, 89.000, 180.000, 2, '采购员小采', '2026-11-28 10:15:00', '采购入库'),
(76, 2, 10, 3, 17, 'XS202611280001', '2026-11-28', -1, 3.000, 23.7600, 71.28, 16.000, 13.000, 3, '销售员小销', '2026-11-28 10:16:00', '销售出库'),
(77, 2, 5, 3, 18, 'XS202611280002', '2026-11-28', -1, 3.000, 79.2000, 237.60, 14.000, 11.000, 3, '销售员小销', '2026-11-28 10:17:00', '销售出库'),
(78, 2, 12, 3, 19, 'XS202611280003', '2026-11-28', -1, 12.000, 9.5000, 114.00, 97.000, 85.000, 3, '销售员小销', '2026-11-28 10:18:00', '销售出库'),
(79, 2, 20, 3, 19, 'XS202611280003', '2026-11-28', -1, 4.000, 17.8200, 71.28, 91.000, 87.000, 3, '销售员小销', '2026-11-28 10:19:00', '销售出库'),
(80, 1, 3, 3, 20, 'XS202611290001', '2026-11-29', -1, 4.000, 27.1600, 108.64, 25.000, 21.000, 3, '销售员小销', '2026-11-29 10:15:00', '销售出库'),
(81, 1, 10, 3, 20, 'XS202611290001', '2026-11-29', -1, 8.000, 23.7600, 190.08, 50.000, 42.000, 3, '销售员小销', '2026-11-29 10:16:00', '销售出库'),
(82, 1, 5, 3, 21, 'XS202611290002', '2026-11-29', -1, 4.000, 79.2000, 316.80, 18.000, 14.000, 3, '销售员小销', '2026-11-29 10:17:00', '销售出库'),
(83, 1, 9, 3, 21, 'XS202611290002', '2026-11-29', -1, 9.000, 47.8680, 430.81, 80.000, 71.000, 3, '销售员小销', '2026-11-29 10:18:00', '销售出库'),
(84, 1, 10, 3, 21, 'XS202611290002', '2026-11-29', -1, 10.000, 23.7600, 237.60, 42.000, 32.000, 3, '销售员小销', '2026-11-29 10:19:00', '销售出库'),
(85, 1, 11, 3, 22, 'XS202611300001', '2026-11-30', -1, 8.000, 37.2400, 297.92, 30.000, 22.000, 3, '销售员小销', '2026-11-30 10:15:00', '销售出库'),
(86, 1, 16, 3, 22, 'XS202611300001', '2026-11-30', -1, 10.000, 41.1600, 411.60, 73.000, 63.000, 3, '销售员小销', '2026-11-30 10:16:00', '销售出库'),
(87, 1, 18, 3, 22, 'XS202611300001', '2026-11-30', -1, 12.000, 7.7600, 93.12, 120.000, 108.000, 3, '销售员小销', '2026-11-30 10:17:00', '销售出库'),
(88, 1, 1, 3, 23, 'XS202611300002', '2026-11-30', -1, 4.000, 21.5600, 86.24, 120.000, 116.000, 3, '销售员小销', '2026-11-30 10:18:00', '销售出库'),
(89, 1, 19, 3, 23, 'XS202611300002', '2026-11-30', -1, 7.000, 16.6700, 116.69, 70.000, 63.000, 3, '销售员小销', '2026-11-30 10:19:00', '销售出库'),
(90, 1, 14, 3, 24, 'XS202612010001', '2026-12-01', -1, 1.000, 15.1500, 15.15, 30.000, 29.000, 3, '销售员小销', '2026-12-01 10:15:00', '销售出库'),
(91, 1, 16, 3, 24, 'XS202612010001', '2026-12-01', -1, 6.000, 41.1600, 246.96, 63.000, 57.000, 3, '销售员小销', '2026-12-01 10:16:00', '销售出库'),
(92, 1, 17, 3, 24, 'XS202612010001', '2026-12-01', -1, 3.000, 36.0000, 108.00, 39.000, 36.000, 3, '销售员小销', '2026-12-01 10:17:00', '销售出库'),
(93, 1, 5, 3, 25, 'XS202612010002', '2026-12-01', -1, 3.000, 79.2000, 237.60, 14.000, 11.000, 3, '销售员小销', '2026-12-01 10:18:00', '销售出库'),
(94, 1, 6, 3, 26, 'XS202612010003', '2026-12-01', -1, 1.000, 73.5000, 73.50, 40.000, 39.000, 3, '销售员小销', '2026-12-01 10:19:00', '销售出库'),
(95, 1, 14, 3, 26, 'XS202612010003', '2026-12-01', -1, 2.000, 15.1500, 30.30, 29.000, 27.000, 3, '销售员小销', '2026-12-01 10:20:00', '销售出库'),
(96, 1, 5, 1, 7, 'CG202612020001', '2026-12-02', 1, 21.000, 80.0000, 1680.00, 11.000, 32.000, 2, '采购员小采', '2026-12-02 10:15:00', '采购入库'),
(97, 1, 6, 1, 7, 'CG202612020001', '2026-12-02', 1, 41.000, 75.0000, 3075.00, 39.000, 80.000, 2, '采购员小采', '2026-12-02 10:16:00', '采购入库'),
(98, 1, 15, 3, 27, 'XS202612020001', '2026-12-02', -1, 7.000, 31.8880, 223.22, 35.000, 28.000, 3, '销售员小销', '2026-12-02 10:17:00', '销售出库'),
(99, 1, 16, 3, 27, 'XS202612020001', '2026-12-02', -1, 7.000, 41.1600, 288.12, 57.000, 50.000, 3, '销售员小销', '2026-12-02 10:18:00', '销售出库'),
(100, 1, 17, 3, 28, 'XS202612030001', '2026-12-03', -1, 6.000, 36.0000, 216.00, 36.000, 30.000, 3, '销售员小销', '2026-12-03 10:15:00', '销售出库'),
(101, 1, 4, 5, 1, 'DB202612040001', '2026-12-04', -1, 4.000, 60.6000, 242.40, 38.000, 34.000, 4, '仓管员小仓', '2026-12-04 10:15:00', '调拨出库'),
(102, 2, 4, 6, 1, 'DB202612040001', '2026-12-04', 1, 4.000, 60.6000, 242.40, 12.000, 16.000, 4, '仓管员小仓', '2026-12-04 10:16:00', '调拨入库'),
(103, 1, 7, 3, 29, 'XS202612040001', '2026-12-04', -1, 8.000, 52.0000, 416.00, 28.000, 20.000, 3, '销售员小销', '2026-12-04 10:17:00', '销售出库'),
(104, 1, 17, 3, 29, 'XS202612040001', '2026-12-04', -1, 4.000, 36.0000, 144.00, 30.000, 26.000, 3, '销售员小销', '2026-12-04 10:18:00', '销售出库'),
(105, 1, 2, 3, 30, 'XS202612040002', '2026-12-04', -1, 3.000, 39.5000, 118.50, 43.000, 40.000, 3, '销售员小销', '2026-12-04 10:19:00', '销售出库'),
(106, 1, 14, 3, 30, 'XS202612040002', '2026-12-04', -1, 7.000, 15.1500, 106.05, 27.000, 20.000, 3, '销售员小销', '2026-12-04 10:20:00', '销售出库'),
(107, 1, 15, 3, 30, 'XS202612040002', '2026-12-04', -1, 1.000, 31.8880, 31.89, 28.000, 27.000, 3, '销售员小销', '2026-12-04 10:21:00', '销售出库'),
(108, 2, 4, 6, 1, 'DB202612040001', '2026-12-04', -1, 4.000, 59.7000, 238.80, 16.000, 12.000, 4, '仓管员小仓', '2026-12-05 10:15:00', '调拨单作废冲销'),
(109, 1, 4, 5, 1, 'DB202612040001', '2026-12-04', 1, 4.000, 60.6000, 242.40, 34.000, 38.000, 4, '仓管员小仓', '2026-12-05 10:16:00', '调拨单作废冲销'),
(110, 2, 3, 3, 31, 'XS202612050001', '2026-12-05', -1, 1.000, 27.7200, 27.72, 16.000, 15.000, 3, '销售员小销', '2026-12-05 10:17:00', '销售出库'),
(111, 2, 6, 3, 31, 'XS202612050001', '2026-12-05', -1, 7.000, 74.2500, 519.75, 26.000, 19.000, 3, '销售员小销', '2026-12-05 10:18:00', '销售出库'),
(112, 2, 17, 3, 31, 'XS202612050001', '2026-12-05', -1, 3.000, 35.6400, 106.92, 16.000, 13.000, 3, '销售员小销', '2026-12-05 10:19:00', '销售出库'),
(113, 1, 14, 1, 8, 'CG202612060001', '2026-12-06', 1, 28.000, 15.0000, 420.00, 20.000, 48.000, 2, '采购员小采', '2026-12-06 10:15:00', '采购入库'),
(114, 1, 5, 3, 32, 'XS202612060001', '2026-12-06', -1, 3.000, 79.7250, 239.18, 32.000, 29.000, 3, '销售员小销', '2026-12-06 10:16:00', '销售出库'),
(115, 1, 11, 3, 32, 'XS202612060001', '2026-12-06', -1, 2.000, 37.2400, 74.48, 22.000, 20.000, 3, '销售员小销', '2026-12-06 10:17:00', '销售出库'),
(116, 1, 4, 3, 33, 'XS202612060002', '2026-12-06', -1, 2.000, 60.6000, 121.20, 38.000, 36.000, 3, '销售员小销', '2026-12-06 10:18:00', '销售出库'),
(117, 1, 1, 3, 34, 'XS202612060003', '2026-12-06', -1, 3.000, 21.5600, 64.68, 116.000, 113.000, 3, '销售员小销', '2026-12-06 10:19:00', '销售出库'),
(118, 1, 11, 3, 34, 'XS202612060003', '2026-12-06', -1, 5.000, 37.2400, 186.20, 20.000, 15.000, 3, '销售员小销', '2026-12-06 10:20:00', '销售出库'),
(119, 1, 6, 3, 35, 'XS202612060004', '2026-12-06', -1, 10.000, 74.2688, 742.69, 80.000, 70.000, 3, '销售员小销', '2026-12-06 10:21:00', '销售出库'),
(120, 1, 8, 3, 35, 'XS202612060004', '2026-12-06', -1, 10.000, 13.5800, 135.80, 80.000, 70.000, 3, '销售员小销', '2026-12-06 10:22:00', '销售出库'),
(121, 1, 5, 3, 32, 'XS202612060001', '2026-12-06', 1, 3.000, 79.7250, 239.18, 29.000, 32.000, 4, '仓管员小仓', '2026-12-07 10:15:00', '销售出库单作废冲销'),
(122, 1, 11, 3, 32, 'XS202612060001', '2026-12-06', 1, 2.000, 37.2400, 74.48, 15.000, 17.000, 4, '仓管员小仓', '2026-12-07 10:16:00', '销售出库单作废冲销'),
(123, 1, 20, 3, 36, 'XS202612070001', '2026-12-07', -1, 8.000, 17.9421, 143.54, 270.000, 262.000, 3, '销售员小销', '2026-12-07 10:17:00', '销售出库'),
(124, 1, 1, 5, 2, 'DB202612080001', '2026-12-08', -1, 10.000, 21.5600, 215.60, 113.000, 103.000, 4, '仓管员小仓', '2026-12-08 10:15:00', '调拨出库'),
(125, 2, 1, 6, 2, 'DB202612080001', '2026-12-08', 1, 10.000, 21.5600, 215.60, 23.000, 33.000, 4, '仓管员小仓', '2026-12-08 10:16:00', '调拨入库'),
(126, 1, 10, 5, 2, 'DB202612080001', '2026-12-08', -1, 6.000, 23.7600, 142.56, 32.000, 26.000, 4, '仓管员小仓', '2026-12-08 10:17:00', '调拨出库'),
(127, 2, 10, 6, 2, 'DB202612080001', '2026-12-08', 1, 6.000, 23.7600, 142.56, 13.000, 19.000, 4, '仓管员小仓', '2026-12-08 10:18:00', '调拨入库'),
(128, 1, 19, 5, 2, 'DB202612080001', '2026-12-08', -1, 10.000, 16.6700, 166.70, 63.000, 53.000, 4, '仓管员小仓', '2026-12-08 10:19:00', '调拨出库'),
(129, 2, 19, 6, 2, 'DB202612080001', '2026-12-08', 1, 10.000, 16.6700, 166.70, 35.000, 45.000, 4, '仓管员小仓', '2026-12-08 10:20:00', '调拨入库'),
(130, 1, 2, 3, 37, 'XS202612080001', '2026-12-08', -1, 1.000, 39.5000, 39.50, 40.000, 39.000, 3, '销售员小销', '2026-12-08 10:21:00', '销售出库'),
(131, 1, 10, 3, 37, 'XS202612080001', '2026-12-08', -1, 5.000, 23.7600, 118.80, 26.000, 21.000, 3, '销售员小销', '2026-12-08 10:22:00', '销售出库'),
(132, 1, 14, 3, 37, 'XS202612080001', '2026-12-08', -1, 4.000, 15.0625, 60.25, 48.000, 44.000, 3, '销售员小销', '2026-12-08 10:23:00', '销售出库'),
(133, 1, 20, 3, 38, 'XS202612080002', '2026-12-08', -1, 8.000, 17.9421, 143.54, 262.000, 254.000, 3, '销售员小销', '2026-12-08 10:24:00', '销售出库'),
(134, 1, 10, 1, 9, 'CG202612090001', '2026-12-09', 1, 39.000, 23.2800, 907.92, 21.000, 60.000, 2, '采购员小采', '2026-12-09 10:15:00', '采购入库'),
(135, 1, 11, 1, 9, 'CG202612090001', '2026-12-09', 1, 23.000, 38.0000, 874.00, 17.000, 40.000, 2, '采购员小采', '2026-12-09 10:16:00', '采购入库'),
(136, 1, 19, 1, 9, 'CG202612090001', '2026-12-09', 1, 67.000, 16.5000, 1105.50, 53.000, 120.000, 2, '采购员小采', '2026-12-09 10:17:00', '采购入库'),
(137, 2, 16, 4, 1, 'XT202612090001', '2026-12-09', 1, 1.000, 41.5800, 41.58, 23.000, 24.000, 3, '销售员小销', '2026-12-09 10:18:00', '销售退货'),
(138, 1, 1, 3, 39, 'XS202612090001', '2026-12-09', -1, 12.000, 21.5600, 258.72, 103.000, 91.000, 3, '销售员小销', '2026-12-09 10:19:00', '销售出库'),
(139, 1, 15, 1, 10, 'CG202612100001', '2026-12-10', 1, 6.000, 31.0000, 186.00, 27.000, 33.000, 2, '采购员小采', '2026-12-10 10:15:00', '采购入库'),
(140, 2, 14, 3, 40, 'XS202612100001', '2026-12-10', -1, 3.000, 14.8500, 44.55, 18.000, 15.000, 3, '销售员小销', '2026-12-10 10:16:00', '销售出库'),
(141, 1, 15, 1, 10, 'CG202612100001', '2026-12-10', -1, 6.000, 31.7265, 190.36, 33.000, 27.000, 4, '仓管员小仓', '2026-12-11 10:15:00', '采购入库单作废冲销'),
(142, 1, 1, 3, 41, 'XS202612110001', '2026-12-11', -1, 11.000, 21.5600, 237.16, 91.000, 80.000, 3, '销售员小销', '2026-12-11 10:16:00', '销售出库'),
(143, 1, 3, 3, 41, 'XS202612110001', '2026-12-11', -1, 4.000, 27.1600, 108.64, 21.000, 17.000, 3, '销售员小销', '2026-12-11 10:17:00', '销售出库'),
(144, 1, 10, 3, 41, 'XS202612110001', '2026-12-11', -1, 4.000, 23.4480, 93.79, 60.000, 56.000, 3, '销售员小销', '2026-12-11 10:18:00', '销售出库'),
(145, 1, 3, 1, 11, 'CG202612120001', '2026-12-12', 1, 23.000, 27.7200, 637.56, 17.000, 40.000, 2, '采购员小采', '2026-12-12 10:15:00', '采购入库'),
(146, 1, 14, 10, 1, 'TZ202612120001', '2026-12-12', -1, 2.000, 15.0625, 30.13, 44.000, 42.000, 4, '仓管员小仓', '2026-12-12 10:16:00', '库存调整-报损'),
(147, 1, 9, 2, 1, 'CT202612120001', '2026-12-12', -1, 2.000, 47.8680, 95.74, 71.000, 69.000, 2, '采购员小采', '2026-12-12 10:17:00', '采购退货'),
(148, 2, 7, 3, 42, 'XS202612120001', '2026-12-12', -1, 1.000, 51.4800, 51.48, 15.000, 14.000, 3, '销售员小销', '2026-12-12 10:18:00', '销售出库'),
(149, 1, 3, 3, 43, 'XS202612120002', '2026-12-12', -1, 12.000, 27.4820, 329.78, 40.000, 28.000, 3, '销售员小销', '2026-12-12 10:19:00', '销售出库'),
(150, 1, 6, 3, 43, 'XS202612120002', '2026-12-12', -1, 7.000, 74.2688, 519.88, 70.000, 63.000, 3, '销售员小销', '2026-12-12 10:20:00', '销售出库'),
(151, 1, 11, 3, 43, 'XS202612120002', '2026-12-12', -1, 7.000, 37.6770, 263.74, 40.000, 33.000, 3, '销售员小销', '2026-12-12 10:21:00', '销售出库'),
(152, 2, 3, 3, 44, 'XS202612120003', '2026-12-12', -1, 4.000, 27.7200, 110.88, 15.000, 11.000, 3, '销售员小销', '2026-12-12 10:22:00', '销售出库'),
(153, 2, 17, 3, 44, 'XS202612120003', '2026-12-12', -1, 1.000, 35.6400, 35.64, 13.000, 12.000, 3, '销售员小销', '2026-12-12 10:23:00', '销售出库'),
(154, 1, 13, 9, 2, 'TZ202612130001', '2026-12-13', 1, 5.000, 11.7007, 58.50, 180.000, 185.000, 4, '仓管员小仓', '2026-12-13 10:15:00', '库存调整-盘盈'),
(155, 1, 18, 3, 45, 'XS202612130001', '2026-12-13', -1, 6.000, 7.7600, 46.56, 108.000, 102.000, 3, '销售员小销', '2026-12-13 10:16:00', '销售出库'),
(156, 1, 20, 3, 45, 'XS202612130001', '2026-12-13', -1, 2.000, 17.9421, 35.88, 254.000, 252.000, 3, '销售员小销', '2026-12-13 10:17:00', '销售出库'),
(157, 1, 18, 3, 46, 'XS202612130002', '2026-12-13', -1, 4.000, 7.7600, 31.04, 102.000, 98.000, 3, '销售员小销', '2026-12-13 10:18:00', '销售出库'),
(158, 1, 18, 1, 12, 'CG202612140001', '2026-12-14', 1, 102.000, 7.7600, 791.52, 98.000, 200.000, 2, '采购员小采', '2026-12-14 10:15:00', '采购入库'),
(159, 1, 6, 3, 47, 'XS202612140001', '2026-12-14', -1, 48.000, 74.2688, 3564.90, 63.000, 15.000, 3, '销售员小销', '2026-12-14 10:16:00', '销售出库'),
(160, 1, 20, 3, 47, 'XS202612140001', '2026-12-14', -1, 192.000, 17.9421, 3444.88, 252.000, 60.000, 3, '销售员小销', '2026-12-14 10:17:00', '销售出库'),
(161, 1, 13, 3, 48, 'XS202612140002', '2026-12-14', -1, 9.000, 11.7007, 105.31, 185.000, 176.000, 3, '销售员小销', '2026-12-14 10:18:00', '销售出库'),
(162, 1, 15, 10, 3, 'TZ202612150001', '2026-12-15', -1, 1.000, 31.7265, 31.73, 27.000, 26.000, 4, '仓管员小仓', '2026-12-15 10:15:00', '库存调整-其他'),
(163, 1, 2, 3, 49, 'XS202612150001', '2026-12-15', -1, 8.000, 39.5000, 316.00, 39.000, 31.000, 3, '销售员小销', '2026-12-15 10:16:00', '销售出库'),
(164, 1, 5, 3, 49, 'XS202612150001', '2026-12-15', -1, 8.000, 79.7252, 637.80, 32.000, 24.000, 3, '销售员小销', '2026-12-15 10:17:00', '销售出库'),
(165, 1, 12, 3, 49, 'XS202612150001', '2026-12-15', -1, 9.000, 9.6000, 86.40, 420.000, 411.000, 3, '销售员小销', '2026-12-15 10:18:00', '销售出库'),
(166, 1, 3, 3, 50, 'XS202612150002', '2026-12-15', -1, 8.000, 27.4820, 219.86, 28.000, 20.000, 3, '销售员小销', '2026-12-15 10:19:00', '销售出库'),
(167, 1, 9, 3, 50, 'XS202612150002', '2026-12-15', -1, 5.000, 47.8680, 239.34, 69.000, 64.000, 3, '销售员小销', '2026-12-15 10:20:00', '销售出库'),
(168, 1, 14, 3, 50, 'XS202612150002', '2026-12-15', -1, 8.000, 15.0625, 120.50, 42.000, 34.000, 3, '销售员小销', '2026-12-15 10:21:00', '销售出库'),
(169, 2, 1, 7, 1, 'PD202612150001', '2026-12-15', 1, 1.000, 21.7133, 21.71, 33.000, 34.000, 4, '仓管员小仓', '2026-12-15 10:22:00', '盘盈'),
(170, 2, 2, 8, 1, 'PD202612150001', '2026-12-15', -1, 1.000, 39.1100, 39.11, 21.000, 20.000, 4, '仓管员小仓', '2026-12-15 10:23:00', '盘亏'),
(171, 1, 15, 10, 3, 'TZ202612150001', '2026-12-15', 1, 1.000, 31.7265, 31.73, 26.000, 27.000, 4, '仓管员小仓', '2026-12-16 10:15:00', '库存调整单作废冲销'),
(172, 1, 19, 3, 51, 'XS202612160001', '2026-12-16', -1, 5.000, 16.5751, 82.88, 120.000, 115.000, 3, '销售员小销', '2026-12-16 10:16:00', '销售出库'),
(173, 1, 7, 3, 52, 'XS202612160002', '2026-12-16', -1, 4.000, 52.0000, 208.00, 20.000, 16.000, 3, '销售员小销', '2026-12-16 10:17:00', '销售出库'),
(174, 1, 14, 3, 52, 'XS202612160002', '2026-12-16', -1, 10.000, 15.0625, 150.63, 34.000, 24.000, 3, '销售员小销', '2026-12-16 10:18:00', '销售出库'),
(175, 1, 7, 1, 13, 'CG202612170001', '2026-12-17', 1, 24.000, 52.0000, 1248.00, 16.000, 40.000, 2, '采购员小采', '2026-12-17 10:15:00', '采购入库'),
(176, 2, 11, 3, 53, 'XS202612170001', '2026-12-17', -1, 2.000, 37.6200, 75.24, 13.000, 11.000, 3, '销售员小销', '2026-12-17 10:16:00', '销售出库'),
(177, 2, 18, 3, 53, 'XS202612170001', '2026-12-17', -1, 3.000, 7.9200, 23.76, 65.000, 62.000, 3, '销售员小销', '2026-12-17 10:17:00', '销售出库'),
(178, 2, 9, 3, 54, 'XS202612170002', '2026-12-17', -1, 2.000, 47.5200, 95.04, 26.000, 24.000, 3, '销售员小销', '2026-12-17 10:18:00', '销售出库'),
(179, 1, 5, 3, 55, 'XS202612180001', '2026-12-18', -1, 1.000, 79.7252, 79.73, 24.000, 23.000, 3, '销售员小销', '2026-12-18 10:15:00', '销售出库'),
(180, 1, 20, 3, 55, 'XS202612180001', '2026-12-18', -1, 6.000, 17.9421, 107.65, 60.000, 54.000, 3, '销售员小销', '2026-12-18 10:16:00', '销售出库'),
(181, 1, 2, 3, 56, 'XS202612180002', '2026-12-18', -1, 6.000, 39.5000, 237.00, 31.000, 25.000, 3, '销售员小销', '2026-12-18 10:17:00', '销售出库'),
(182, 1, 8, 3, 56, 'XS202612180002', '2026-12-18', -1, 10.000, 13.5800, 135.80, 70.000, 60.000, 3, '销售员小销', '2026-12-18 10:18:00', '销售出库'),
(183, 1, 15, 3, 56, 'XS202612180002', '2026-12-18', -1, 5.000, 31.7266, 158.63, 27.000, 22.000, 3, '销售员小销', '2026-12-18 10:19:00', '销售出库');

INSERT INTO inv_stock (id, warehouse_id, product_id, quantity, avg_cost, update_time) VALUES
(1, 1, 1, 80.000, 21.5600, '2026-12-11 10:16:00'),
(2, 1, 2, 25.000, 39.5000, '2026-12-18 10:17:00'),
(3, 1, 3, 20.000, 27.4820, '2026-12-15 10:19:00'),
(4, 1, 4, 36.000, 60.6000, '2026-12-06 10:18:00'),
(5, 1, 5, 23.000, 79.7252, '2026-12-18 10:15:00'),
(6, 1, 6, 15.000, 74.2688, '2026-12-14 10:16:00'),
(7, 1, 7, 40.000, 52.0000, '2026-12-17 10:15:00'),
(8, 1, 8, 60.000, 13.5800, '2026-12-18 10:18:00'),
(9, 1, 9, 64.000, 47.8680, '2026-12-15 10:20:00'),
(10, 1, 10, 56.000, 23.4480, '2026-12-11 10:18:00'),
(11, 1, 11, 33.000, 37.6770, '2026-12-12 10:21:00'),
(12, 1, 12, 411.000, 9.6000, '2026-12-15 10:18:00'),
(13, 1, 13, 176.000, 11.7007, '2026-12-14 10:18:00'),
(14, 1, 14, 24.000, 15.0625, '2026-12-16 10:18:00'),
(15, 1, 15, 22.000, 31.7266, '2026-12-18 10:19:00'),
(16, 1, 16, 50.000, 41.1600, '2026-12-02 10:18:00'),
(17, 1, 17, 26.000, 36.0000, '2026-12-04 10:18:00'),
(18, 1, 18, 200.000, 7.7600, '2026-12-14 10:15:00'),
(19, 1, 19, 115.000, 16.5751, '2026-12-16 10:16:00'),
(20, 1, 20, 54.000, 17.9421, '2026-12-18 10:16:00'),
(21, 2, 1, 34.000, 21.7132, '2026-12-15 10:22:00'),
(22, 2, 2, 20.000, 39.1100, '2026-12-15 10:23:00'),
(23, 2, 3, 11.000, 27.7200, '2026-12-12 10:22:00'),
(24, 2, 4, 12.000, 59.7000, '2026-12-05 10:15:00'),
(25, 2, 5, 11.000, 79.2000, '2026-11-28 10:17:00'),
(26, 2, 6, 19.000, 74.2500, '2026-12-05 10:18:00'),
(27, 2, 7, 14.000, 51.4800, '2026-12-12 10:18:00'),
(28, 2, 8, 39.000, 13.8600, '2026-11-19 10:42:00'),
(29, 2, 9, 24.000, 47.5200, '2026-12-17 10:18:00'),
(30, 2, 10, 19.000, 23.7600, '2026-12-08 10:18:00'),
(31, 2, 11, 11.000, 37.6200, '2026-12-17 10:16:00'),
(32, 2, 12, 85.000, 9.5000, '2026-11-28 10:18:00'),
(33, 2, 13, 58.000, 11.8800, '2026-11-19 10:47:00'),
(34, 2, 14, 15.000, 14.8500, '2026-12-10 10:16:00'),
(35, 2, 15, 16.000, 31.6800, '2026-11-19 10:49:00'),
(36, 2, 16, 24.000, 41.5800, '2026-12-09 10:18:00'),
(37, 2, 17, 12.000, 35.6400, '2026-12-12 10:23:00'),
(38, 2, 18, 62.000, 7.9200, '2026-12-17 10:17:00'),
(39, 2, 19, 45.000, 16.4133, '2026-12-08 10:20:00'),
(40, 2, 20, 87.000, 17.8200, '2026-11-28 10:19:00');
