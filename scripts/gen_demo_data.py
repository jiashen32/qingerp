#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
演示数据生成器：按移动加权平均规则模拟近 30 天的采购入库、销售出库、退货、调整、盘点、调拨、收付款，
直接生成与业务规则（设计文档 §6.2 / §6.6）100% 一致的 sql/03_demo_data.sql。

用法：python scripts/gen_demo_data.py [--date YYYY-MM-DD] [--out sql/03_demo_data.sql]
默认基准日期为系统当天（今天是 offset 0，最早为 offset -29）。
"""
import argparse
import datetime as dt
import random
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

Q4 = Decimal("0.0001")
Q3 = Decimal("0.001")
Q2 = Decimal("0.01")

# 业务类型（与 common.enums.BizType 一致）
PUR_IN, PUR_RET, SAL_OUT, SAL_RET, TR_OUT, TR_IN, CHK_GAIN, CHK_LOSS, ADJ_IN, ADJ_OUT = 1, 2, 3, 4, 5, 6, 7, 8, 9, 10
DIR_IN, DIR_OUT = 1, -1

ADJ_TYPE = {1: "盘盈", 2: "盘亏", 3: "报损", 4: "报溢", 5: "其他"}
PAY_METHOD = {"现金": 1, "银行转账": 2, "微信": 3, "支付宝": 4, "其他": 5}
USERS = {1: "系统管理员", 2: "采购员小采", 3: "销售员小销", 4: "仓管员小仓", 5: "老板"}


def r4(x):
    return Decimal(x).quantize(Q4, rounding=ROUND_HALF_UP)


def r3(x):
    return Decimal(x).quantize(Q3, rounding=ROUND_HALF_UP)


def r2(x):
    return Decimal(x).quantize(Q2, rounding=ROUND_HALF_UP)


def D(x):
    return Decimal(str(x))


def esc(s):
    if s is None:
        return "NULL"
    return "'" + str(s).replace("\\", "\\\\").replace("'", "''") + "'"


def fmt(x):
    if x is None:
        return "NULL"
    if isinstance(x, Decimal):
        return format(x, "f")
    if isinstance(x, bool):
        return "1" if x else "0"
    if isinstance(x, int):
        return str(x)
    if isinstance(x, dt.date):
        return "'" + x.strftime("%Y-%m-%d") + "'"
    return esc(str(x))


# ---------------------------------------------------------------------------
# 基础资料
# ---------------------------------------------------------------------------
CATEGORIES = [
    (1, "饮料酒水"), (2, "休闲零食"), (3, "粮油调味"), (4, "日用百货"),
    (5, "文具办公"), (6, "个护清洁"), (7, "乳品烘焙"), (8, "冷冻食品"),
]

# id, sku, name, cat, spec, unit, barcode, purchase, sale, min, max, remark
PRODUCTS = [
    (1, "P001", "农夫山泉饮用水", 1, "550ml*24瓶", "箱", "6900000000001", "22.0", "28.0", "20", "200", "整箱装"),
    (2, "P002", "可口可乐", 1, "330ml*24罐", "箱", "6900000000002", "39.5", "48.0", "15", "150", "整箱装"),
    (3, "P003", "康师傅冰红茶", 1, "500ml*15瓶", "箱", "6900000000003", "28.0", "36.0", "10", "100", None),
    (4, "P004", "乐事薯片原味", 2, "70g*20袋", "箱", "6900000000004", "60.0", "78.0", "10", "100", None),
    (5, "P005", "奥利奥夹心饼干", 2, "116g*24盒", "箱", "6900000000005", "80.0", "102.0", "8", "80", None),
    (6, "P006", "三只松鼠每日坚果", 2, "30袋", "箱", "6900000000006", "75.0", "98.0", "20", "80", None),
    (7, "P007", "金龙鱼调和油", 3, "5L", "桶", "6900000000007", "52.0", "65.0", "10", "40", None),
    (8, "P008", "海天酱油", 3, "1.9L", "瓶", "6900000000008", "14.0", "19.5", "30", "50", None),
    (9, "P009", "福临门东北大米", 3, "10kg", "袋", "6900000000009", "48.0", "58.0", "20", "100", None),
    (10, "P010", "超能洗衣液", 4, "3kg", "瓶", "6900000000010", "24.0", "32.0", "15", "100", None),
    (11, "P011", "维达抽纸", 4, "3层*24包", "箱", "6900000000011", "38.0", "49.0", "10", "80", None),
    (12, "P012", "得力中性笔", 5, "0.5mm*12支", "盒", "6900000000012", "9.6", "14.0", "80", "300", None),
    (13, "P013", "晨光笔记本", 5, "A5*5本", "包", "6900000000013", "12.0", "18.0", "45", "200", None),
    (14, "P014", "舒肤佳香皂", 6, "115g*3块", "组", "6900000000014", "15.0", "22.0", "12", "80", None),
    (15, "P015", "飘柔洗发水", 6, "750ml", "瓶", "6900000000015", "32.0", "42.0", "10", "60", None),
    (16, "P016", "伊利纯牛奶", 7, "250ml*24盒", "箱", "6900000000016", "42.0", "54.0", "20", "120", None),
    (17, "P017", "蒙牛酸奶", 7, "200g*12盒", "箱", "6900000000017", "36.0", "46.0", "10", "80", None),
    (18, "P018", "面包新语吐司", 7, "400g", "袋", "6900000000018", "8.0", "12.0", "50", "300", None),
    (19, "P019", "思念速冻水饺", 8, "1kg", "袋", "6900000000019", "16.5", "23.0", "30", "150", None),
    (20, "P020", "湾仔码头汤圆", 8, "500g", "袋", "6900000000020", "18.0", "25.0", "70", "200", None),
]
PROD = {p[0]: dict(id=p[0], sku=p[1], name=p[2], cat=p[3], spec=p[4], unit=p[5], barcode=p[6],
                   purchase=D(p[7]), sale=D(p[8]), min=D(p[9]), max=D(p[10]), remark=p[11]) for p in PRODUCTS}

CUSTOMERS = [
    (1, "C001", "华润万家超市", "张经理", "13900000001", "广州市天河区体育西路 101 号", "50000.00", "1200.00"),
    (2, "C002", "永辉超市", "李经理", "13900000002", "广州市越秀区中山五路 88 号", "30000.00", "0.00"),
    (3, "C003", "美宜佳便利店", "王店长", "13900000003", "广州市海珠区江南大道 56 号", "10000.00", "300.00"),
    (4, "C004", "家和餐饮管理有限公司", "赵总", "13900000004", "广州市番禺区市桥路 18 号", "20000.00", "0.00"),
    (5, "C005", "宏达商贸批发部", "刘老板", "13900000005", "广州市白云区机场路 230 号", "40000.00", "500.00"),
    (6, "C006", "校园超市", "陈老师", "13900000006", "广州市大学城贝岗路 9 号", "8000.00", "0.00"),
]

SUPPLIERS = [
    (1, "S001", "广州盛达饮料贸易有限公司", "孙经理", "13700000001", "广州市黄埔区物流园 A 区 12 号", "800.00"),
    (2, "S002", "东莞丰裕食品批发部", "周经理", "13700000002", "东莞市万江区食品城 33 号", "0.00"),
    (3, "S003", "佛山粮油日化供应链", "吴经理", "13700000003", "佛山市南海区商贸城 5 栋", "400.00"),
    (4, "S004", "深圳优选百货商贸", "郑经理", "13700000004", "深圳市龙岗区批发市场 8 号", "0.00"),
]

WAREHOUSES = [
    (1, "WH001", "主仓库", "小仓", "13800000004", "总部仓库", 1),
    (2, "WH002", "门店仓", "小仓", "13800000004", "中心门店后仓", 0),
]


class DemoBuilder:
    def __init__(self, base: dt.date, out_path: Path):
        self.base = base
        self.out_path = out_path
        self.rnd = random.Random(20261218)
        self.stock = {}          # (wh, pid) -> [qty, avg]
        self.flow_cursor = {}    # date -> n
        self.seq = {}            # (prefix, yyyymmdd) -> n
        self.flows = []
        self.pur_orders = []
        self.pur_order_items = []
        self.pur_returns = []
        self.pur_return_items = []
        self.sal_orders = []
        self.sal_order_items = []
        self.sal_returns = []
        self.sal_return_items = []
        self.adjusts = []
        self.adjust_items = []
        self.checks = []
        self.check_items = []
        self.transfers = []
        self.transfer_items = []
        self.payments = []
        self.ids = dict(pur=0, pur_item=0, pur_ret=0, pur_ret_item=0, sal=0, sal_item=0, sal_ret=0,
                        sal_ret_item=0, adjust=0, adjust_item=0, check=0, check_item=0, transfer=0,
                        transfer_item=0, payment=0, flow=0)
        self.check_actual = {}   # check_id -> {pid: actual}

    # ---------------- 工具 ----------------
    def day(self, off):
        return self.base + dt.timedelta(days=off)

    def ds(self, d):
        return d.strftime("%Y-%m-%d")

    def dts(self, d, hh, mm=0):
        return d.strftime("%Y-%m-%d") + " %02d:%02d:00" % (hh, mm)

    def next_no(self, prefix, d):
        k = (prefix, d.strftime("%Y%m%d"))
        self.seq[k] = self.seq.get(k, 0) + 1
        return "%s%s%04d" % (prefix, d.strftime("%Y%m%d"), self.seq[k])

    def next_flow_time(self, d):
        n = self.flow_cursor.get(d, 0)
        self.flow_cursor[d] = n + 1
        total = 10 * 60 + 15 + n
        return self.dts(d, total // 60, total % 60)

    def sid(self, k):
        self.ids[k] += 1
        return self.ids[k]

    def sup_name(self, sid):
        return next(s[2] for s in SUPPLIERS if s[0] == sid)

    def cus_name(self, cid):
        return next(c[2] for c in CUSTOMERS if c[0] == cid)

    # ---------------- 库存原语 ----------------
    def _add_flow(self, wh, pid, biz_type, biz_id, biz_no, biz_date, direction, qty, price, amount,
                  before, after, oper_id, oper_name, remark, oper_d):
        fid = self.sid("flow")
        self.flows.append(dict(id=fid, wh=wh, pid=pid, biz_type=biz_type, biz_id=biz_id, biz_no=biz_no,
                               biz_date=self.ds(biz_date), direction=direction, qty=qty, price=price,
                               amount=amount, before=before, after=after, oper_id=oper_id,
                               oper_name=oper_name, oper_time=self.next_flow_time(oper_d), remark=remark))

    def stock_in(self, wh, pid, qty, price, biz_type, biz_id, biz_no, biz_date, remark,
                 oper_id, oper_name, oper_d=None):
        oper_d = oper_d or biz_date
        qty = r3(qty)
        key = (wh, pid)
        old_qty, old_avg = self.stock.get(key, [Decimal("0.000"), Decimal("0.0000")])
        if price is None:
            price = old_avg if old_avg > 0 else PROD[pid]["purchase"]
        price = r4(price)
        amount = r2(qty * price)
        new_qty = r3(old_qty + qty)
        if new_qty == 0:
            new_avg = old_avg
        else:
            new_avg = r4((old_avg * old_qty + amount) / new_qty)
        self.stock[key] = [new_qty, new_avg]
        self._add_flow(wh, pid, biz_type, biz_id, biz_no, biz_date, DIR_IN, qty, price, amount,
                       old_qty, new_qty, oper_id, oper_name, remark, oper_d)
        return price, amount, new_avg

    def stock_out(self, wh, pid, qty, biz_type, biz_id, biz_no, biz_date, remark,
                  oper_id, oper_name, oper_d=None):
        oper_d = oper_d or biz_date
        qty = r3(qty)
        key = (wh, pid)
        old_qty, avg = self.stock.get(key, [Decimal("0.000"), Decimal("0.0000")])
        if old_qty < qty:
            raise AssertionError("库存不足 wh=%s pid=%s have=%s need=%s (%s %s)" %
                                 (wh, pid, old_qty, qty, biz_type, biz_no))
        price = r4(avg)
        amount = r2(qty * price)
        new_qty = r3(old_qty - qty)
        self.stock[key] = [new_qty, avg]
        self._add_flow(wh, pid, biz_type, biz_id, biz_no, biz_date, DIR_OUT, qty, price, amount,
                       old_qty, new_qty, oper_id, oper_name, remark, oper_d)
        return price, amount

    # ---------------- 收付款 ----------------
    def pay(self, ptype, order, partner_id, partner_name, amount, d, method, remark, user_id):
        amount = r2(D(amount))
        pid = self.sid("payment")
        prefix = "FK" if ptype == 2 else "SK"
        no = self.next_no(prefix, d)
        self.payments.append(dict(id=pid, no=no, type=ptype, order_id=order["id"], order_no=order["no"],
                                  partner_id=partner_id, partner_name=partner_name, amount=amount,
                                  date=d, method=PAY_METHOD[method], remark=remark, user_id=user_id,
                                  create_time=self.dts(d, 15, 30)))
        field = "paid" if ptype == 2 else "received"
        order[field] = r2(order[field] + amount)
        if order[field] > order["total_amount"]:
            raise AssertionError("收付款超过单据总额: %s" % order["no"])

    # ---------------- 采购入库 ----------------
    def purchase(self, d, supplier_id, wh, items, draft=False, remark=None, handler_id=2):
        """items: [(pid, qty, price)]"""
        oid = self.sid("pur")
        no = self.next_no("CG", d)
        rows = []
        total_qty = Decimal("0.000")
        total_amount = Decimal("0.00")
        for pid, q, p in items:
            q = r3(D(q))
            p = r4(D(p))
            amt = r2(q * p)
            rid = self.sid("pur_item")
            rows.append(dict(id=rid, order_id=oid, product_id=pid, qty=q, price=p, amount=amt))
            total_qty += q
            total_amount += amt
        rec = dict(id=oid, no=no, date=d, supplier_id=supplier_id, warehouse_id=wh, handler_id=handler_id,
                   total_qty=total_qty, total_amount=total_amount, paid=Decimal("0.00"),
                   status=0 if draft else 1, remark=remark,
                   audit_by=None if draft else handler_id,
                   audit_time=None if draft else self.dts(d, 10, 0),
                   create_time=self.dts(d, 8, 30))
        if not draft:
            for row in sorted(rows, key=lambda r: (wh, r["product_id"])):
                self.stock_in(wh, row["product_id"], row["qty"], row["price"], PUR_IN, oid, no, d,
                              "采购入库", handler_id, USERS[handler_id])
        self.pur_orders.append(rec)
        self.pur_order_items.extend(rows)
        return rec

    def void_purchase(self, d, order):
        rows = [i for i in self.pur_order_items if i["order_id"] == order["id"]]
        for row in sorted(rows, key=lambda r: r["product_id"]):
            self.stock_out(order["warehouse_id"], row["product_id"], row["qty"], PUR_IN,
                           order["id"], order["no"], order["date"], "采购入库单作废冲销",
                           4, USERS[4], oper_d=d)
        order["status"] = 2

    # ---------------- 采购退货 ----------------
    def purchase_return(self, d, order, items):
        """items: [(source_item, qty, price)]"""
        rid = self.sid("pur_ret")
        no = self.next_no("CT", d)
        rows = []
        tq = Decimal("0.000")
        ta = Decimal("0.00")
        for sit, q, p in items:
            q = r3(D(q))
            p = r4(D(p))
            amt = r2(q * p)
            irid = self.sid("pur_ret_item")
            rows.append(dict(id=irid, return_id=rid, source_item_id=sit["id"], product_id=sit["product_id"],
                             qty=q, price=p, amount=amt, cost_price=None, cost_amount=None))
            tq += q
            ta += amt
        rec = dict(id=rid, no=no, source_order_id=order["id"], supplier_id=order["supplier_id"],
                   warehouse_id=order["warehouse_id"], date=d, handler_id=2, total_qty=tq,
                   total_amount=ta, status=1, remark=None, audit_by=2,
                   audit_time=self.dts(d, 10, 30), create_time=self.dts(d, 9, 0))
        wh = order["warehouse_id"]
        for row in sorted(rows, key=lambda r: r["product_id"]):
            price, amount = self.stock_out(wh, row["product_id"], row["qty"], PUR_RET, rid, no, d,
                                           "采购退货", 2, USERS[2])
            row["cost_price"] = price
            row["cost_amount"] = amount
        self.pur_returns.append(rec)
        self.pur_return_items.extend(rows)
        return rec

    # ---------------- 销售出库 ----------------
    def sale(self, d, customer_id, wh, items, draft=False, remark=None, receipt_ratio=None,
             off=0, salesperson_id=3):
        """items: [(pid, qty, price)]；receipt_ratio: None/'full'/'half'/'third'"""
        oid = self.sid("sal")
        no = self.next_no("XS", d)
        rows = []
        tq = Decimal("0.000")
        ta = Decimal("0.00")
        for pid, q, p in items:
            q = r3(D(q))
            p = r4(D(p))
            amt = r2(q * p)
            rid = self.sid("sal_item")
            rows.append(dict(id=rid, order_id=oid, product_id=pid, qty=q, price=p, amount=amt,
                             cost_price=None, cost_amount=None))
            tq += q
            ta += amt
        rec = dict(id=oid, no=no, date=d, customer_id=customer_id, warehouse_id=wh,
                   salesperson_id=salesperson_id, total_qty=tq, total_amount=ta, received=Decimal("0.00"),
                   status=0 if draft else 1, remark=remark,
                   audit_by=None if draft else salesperson_id,
                   audit_time=None if draft else self.dts(d, 10, 0),
                   create_time=self.dts(d, 8, 30))
        self.sal_orders.append(rec)
        self.sal_order_items.extend(rows)
        if not draft:
            for row in sorted(rows, key=lambda r: (wh, r["product_id"])):
                price, amount = self.stock_out(wh, row["product_id"], row["qty"], SAL_OUT, oid, no, d,
                                               "销售出库", salesperson_id, USERS[salesperson_id])
                row["cost_price"] = price
                row["cost_amount"] = amount
            if receipt_ratio:
                if receipt_ratio == "full":
                    amt = ta
                elif receipt_ratio == "half":
                    amt = r2(ta * Decimal("0.5"))
                else:
                    amt = r2(ta * Decimal("0.3"))
                if amt > 0:
                    pd = d if (off >= 0 or self.rnd.random() < 0.6) else d + dt.timedelta(days=1)
                    self.pay(1, rec, customer_id, self.cus_name(customer_id), amt, pd,
                             self.rnd.choice(["微信", "银行转账", "支付宝", "现金"]), "销售收款", salesperson_id)
        return rec

    def void_sale(self, d, order):
        rows = [i for i in self.sal_order_items if i["order_id"] == order["id"]]
        for row in sorted(rows, key=lambda r: r["product_id"]):
            self.stock_in(order["warehouse_id"], row["product_id"], row["qty"], row["cost_price"],
                          SAL_OUT, order["id"], order["no"], order["date"], "销售出库单作废冲销",
                          4, USERS[4], oper_d=d)
        order["status"] = 2

    # ---------------- 销售退货 ----------------
    def sales_return(self, d, order, items):
        """items: [(source_item, qty, price)]"""
        rid = self.sid("sal_ret")
        no = self.next_no("XT", d)
        rows = []
        tq = Decimal("0.000")
        ta = Decimal("0.00")
        for sit, q, p in items:
            q = r3(D(q))
            p = r4(D(p))
            amt = r2(q * p)
            irid = self.sid("sal_ret_item")
            rows.append(dict(id=irid, return_id=rid, source_item_id=sit["id"], product_id=sit["product_id"],
                             qty=q, price=p, amount=amt, cost_price=None, cost_amount=None))
            tq += q
            ta += amt
        rec = dict(id=rid, no=no, source_order_id=order["id"], customer_id=order["customer_id"],
                   warehouse_id=order["warehouse_id"], date=d, salesperson_id=3, total_qty=tq,
                   total_amount=ta, status=1, remark=None, audit_by=3,
                   audit_time=self.dts(d, 10, 30), create_time=self.dts(d, 9, 0))
        wh = order["warehouse_id"]
        for row in sorted(rows, key=lambda r: r["product_id"]):
            sit = next(x for x in items if x[0]["id"] == row["source_item_id"])[0]
            cost = sit["cost_price"]
            price, amount, _ = self.stock_in(wh, row["product_id"], row["qty"], cost, SAL_RET, rid, no, d,
                                             "销售退货", 3, USERS[3])
            row["cost_price"] = price
            row["cost_amount"] = amount
        self.sal_returns.append(rec)
        self.sal_return_items.extend(rows)
        return rec

    # ---------------- 库存调整 ----------------
    def adjust(self, d, wh, adjust_type, items, reason=None, draft=False, remark=None):
        """items: [(pid, signed_qty, price_or_None)]"""
        aid = self.sid("adjust")
        no = self.next_no("TZ", d)
        rows = []
        for pid, q, p in items:
            irid = self.sid("adjust_item")
            rows.append(dict(id=irid, adjust_id=aid, product_id=pid, qty=r3(D(q)),
                             price=None if p is None else r4(D(p)), amount=None))
        rec = dict(id=aid, no=no, date=d, warehouse_id=wh, adjust_type=adjust_type, reason=reason,
                   status=0 if draft else 1, remark=remark, audit_by=None if draft else 4,
                   audit_time=None if draft else self.dts(d, 11, 0),
                   create_time=self.dts(d, 9, 30))
        if not draft:
            for row in sorted(rows, key=lambda r: r["product_id"]):
                if row["qty"] > 0:
                    price, amount, _ = self.stock_in(wh, row["product_id"], row["qty"], row["price"], ADJ_IN,
                                                     aid, no, d, "库存调整-" + ADJ_TYPE[adjust_type], 4, USERS[4])
                    row["price"] = price
                    row["amount"] = amount
                else:
                    price, amount = self.stock_out(wh, row["product_id"], -row["qty"], ADJ_OUT, aid, no, d,
                                                   "库存调整-" + ADJ_TYPE[adjust_type], 4, USERS[4])
                    row["price"] = price
                    row["amount"] = amount
        self.adjusts.append(rec)
        self.adjust_items.extend(rows)
        return rec

    def void_adjust(self, d, adj):
        rows = [i for i in self.adjust_items if i["adjust_id"] == adj["id"]]
        for row in sorted(rows, key=lambda r: r["product_id"]):
            if row["qty"] > 0:
                self.stock_out(adj["warehouse_id"], row["product_id"], row["qty"], ADJ_IN, adj["id"], adj["no"],
                               adj["date"], "库存调整单作废冲销", 4, USERS[4], oper_d=d)
            else:
                self.stock_in(adj["warehouse_id"], row["product_id"], -row["qty"], row["price"], ADJ_OUT,
                              adj["id"], adj["no"], adj["date"], "库存调整单作废冲销", 4, USERS[4], oper_d=d)
        adj["status"] = 2

    # ---------------- 库存盘点 ----------------
    def create_check(self, d, wh, remark=None):
        cid = self.sid("check")
        no = self.next_no("PD", d)
        items = []
        for (w, pid), (qty, avg) in sorted(self.stock.items()):
            if w == wh and qty > 0:
                irid = self.sid("check_item")
                items.append(dict(id=irid, check_id=cid, product_id=pid, book_qty=r3(qty),
                                  actual_qty=None, diff_qty=None, cost_price=None))
        rec = dict(id=cid, no=no, date=d, warehouse_id=wh, status=0, remark=remark,
                   audit_by=None, audit_time=None, create_time=self.dts(d, 9, 20))
        self.checks.append(rec)
        self.check_items.extend(items)
        return rec

    def check_set_actual(self, check, deltas):
        """deltas: {pid: delta relative to snapshot}；其余行按账面数实盘"""
        for it in self.check_items:
            if it["check_id"] == check["id"]:
                delta = D(deltas.get(it["product_id"], 0))
                it["actual_qty"] = r3(it["book_qty"] + delta)

    def check_audit(self, d, check):
        rows = [i for i in self.check_items if i["check_id"] == check["id"]]
        wh = check["warehouse_id"]
        for it in sorted(rows, key=lambda r: r["product_id"]):
            if it["actual_qty"] is None:
                continue
            live = self.stock.get((wh, it["product_id"]), [Decimal("0.000"), Decimal("0.0000")])[0]
            book = r3(live)
            diff = r3(it["actual_qty"] - book)
            it["book_qty"] = book
            it["diff_qty"] = diff
            if diff > 0:
                price, amount, _ = self.stock_in(wh, it["product_id"], diff, None, CHK_GAIN, check["id"],
                                                 check["no"], d, "盘盈", 4, USERS[4])
                it["cost_price"] = price
            elif diff < 0:
                price, amount = self.stock_out(wh, it["product_id"], -diff, CHK_LOSS, check["id"],
                                               check["no"], d, "盘亏", 4, USERS[4])
                it["cost_price"] = price
        check["status"] = 1
        check["audit_by"] = 4
        check["audit_time"] = self.dts(d, 17, 0)

    # ---------------- 库存调拨 ----------------
    def transfer(self, d, from_wh, to_wh, items, draft=False, remark=None):
        """items: [(pid, qty)]"""
        tid = self.sid("transfer")
        no = self.next_no("DB", d)
        rows = []
        for pid, q in items:
            irid = self.sid("transfer_item")
            rows.append(dict(id=irid, transfer_id=tid, product_id=pid, qty=r3(D(q)), cost_price=None))
        rec = dict(id=tid, no=no, date=d, from_wh=from_wh, to_wh=to_wh, status=0 if draft else 1,
                   remark=remark, audit_by=None if draft else 4,
                   audit_time=None if draft else self.dts(d, 11, 0),
                   create_time=self.dts(d, 9, 40))
        if not draft:
            for row in sorted(rows, key=lambda r: r["product_id"]):
                price, amount = self.stock_out(from_wh, row["product_id"], row["qty"], TR_OUT, tid, no, d,
                                               "调拨出库", 4, USERS[4])
                row["cost_price"] = price
                self.stock_in(to_wh, row["product_id"], row["qty"], price, TR_IN, tid, no, d,
                              "调拨入库", 4, USERS[4])
        self.transfers.append(rec)
        self.transfer_items.extend(rows)
        return rec

    def void_transfer(self, d, tr):
        rows = [i for i in self.transfer_items if i["transfer_id"] == tr["id"]]
        for row in sorted(rows, key=lambda r: r["product_id"]):
            self.stock_out(tr["to_wh"], row["product_id"], row["qty"], TR_IN, tr["id"], tr["no"],
                           tr["date"], "调拨单作废冲销", 4, USERS[4], oper_d=d)
            self.stock_in(tr["from_wh"], row["product_id"], row["qty"], row["cost_price"], TR_OUT,
                          tr["id"], tr["no"], tr["date"], "调拨单作废冲销", 4, USERS[4], oper_d=d)
        tr["status"] = 2

    # ======================================================================
    # 业务编排
    # ======================================================================
    def step_initial(self):
        d = self.day(-29)
        init_wh1 = [(1, 120), (2, 60), (3, 40), (4, 40), (5, 30), (6, 40), (7, 30), (8, 80), (9, 60),
                    (10, 50), (11, 30), (12, 420), (13, 100), (14, 30), (15, 24), (16, 80), (17, 40),
                    (18, 120), (19, 70), (20, 90)]
        phases = [Decimal("0.98"), Decimal("1.00"), Decimal("0.97"), Decimal("1.01"), Decimal("0.99")]
        items = [(pid, q, r2(PROD[pid]["purchase"] * phases[i % len(phases)]))
                 for i, (pid, q) in enumerate(init_wh1)]
        rec = self.purchase(d, 1, 1, items, remark="期初建账：主仓库首批采购入库")
        self.pay(2, rec, 1, self.sup_name(1), r2(rec["total_amount"] * Decimal("0.70")), d,
                 "银行转账", "期初采购付款", 2)

        # 门店仓：全品类铺货，数量略高于库存下限（避免无意义的大量缺货预警）
        init_wh2 = [(p[0], int(D(p[9]) + max(6, int(D(p[9]) * Decimal("0.3"))))) for p in PRODUCTS]
        items2 = [(pid, q, r2(PROD[pid]["purchase"] * Decimal("0.99"))) for pid, q in init_wh2]
        self.purchase(d, 2, 2, items2, remark="期初建账：门店仓首批铺货")
        # 期初草稿采购单（展示草稿状态）
        self.purchase(d, 3, 1, [(7, 10, D("51.50")), (8, 20, D("13.80"))], draft=True,
                      remark="月度补货计划（草稿，未审核不影响库存）")

    def replenish(self, d, off):
        items = []
        for p in PRODUCTS:
            pid = p[0]
            mn = PROD[pid]["min"]
            if pid in (6, 20) and off >= -5:
                continue
            have = self.stock.get((1, pid), [Decimal("0.000")])[0]
            if have < mn * 2:
                target = mn * 4
                q = int(target - have)
                if q > 0:
                    factor = self.rnd.choice([Decimal("0.97"), Decimal("0.98"), Decimal("0.99"),
                                              Decimal("1.00"), Decimal("1.02")])
                    items.append((pid, q, r2(PROD[pid]["purchase"] * factor)))
        if not items:
            return
        supplier_id = 1 + (abs(off) % 4)
        rec = self.purchase(d, supplier_id, 1, items, remark="日常补货采购")
        r = self.rnd.random()
        if r < 0.45:
            self.pay(2, rec, supplier_id, self.sup_name(supplier_id), rec["total_amount"], d,
                     "银行转账", "采购付款", 2)
        elif r < 0.65:
            self.pay(2, rec, supplier_id, self.sup_name(supplier_id),
                     r2(rec["total_amount"] * Decimal("0.5")), d, "微信", "采购付款", 2)

    def daily_sales(self, d, off):
        n = 2 if off == 0 else self.rnd.choice([1, 2, 2, 3])
        for _ in range(n):
            wh = 1 if (off == -3 or self.rnd.random() < 0.8) else 2
            cust = self.rnd.choice([1, 2, 3, 4, 5, 6])
            k = self.rnd.choice([1, 2, 2, 3])
            avail = [p for p in PRODUCTS if self.stock.get((wh, p[0]), [Decimal("0.000")])[0] >= 5]
            if not avail:
                continue
            picks = self.rnd.sample(avail, min(k, len(avail)))
            items = []
            for p in picks:
                pid = p[0]
                have = self.stock[(wh, pid)][0]
                maxq = max(1, min(int(have * Decimal("0.30")), 12))
                q = self.rnd.randint(1, maxq)
                factor = self.rnd.choice([Decimal("1"), Decimal("1"), Decimal("1"),
                                          Decimal("0.98"), Decimal("0.95")])
                items.append((pid, q, r2(PROD[pid]["sale"] * factor)))
            if items:
                ratio = self.rnd.choice([None, None, "full", "half", "third"])
                self.sale(d, cust, wh, items, receipt_ratio=ratio, off=off)

    def clearance_sale(self, d):
        items = []
        for pid, target in ((6, Decimal("15")), (20, Decimal("60"))):
            have = self.stock.get((1, pid), [Decimal("0.000")])[0]
            q = have - target
            if q > 0:
                items.append((pid, q, PROD[pid]["sale"]))
        if items:
            self.sale(d, 1, 1, items, receipt_ratio="full", off=-4,
                      remark="季节性清仓：尾货低价出货")

    def make_sales_return(self, d):
        cands = []
        for o in self.sal_orders:
            if o["status"] != 1 or o["date"] >= d:
                continue
            for it in self.sal_order_items:
                if it["order_id"] == o["id"] and it["qty"] >= 2 and it["product_id"] not in (6, 20):
                    cands.append((o, it))
        if not cands:
            return
        o, it = self.rnd.choice(cands)
        self.sales_return(d, o, [(it, Decimal("1"), it["price"])])

    def make_purchase_return(self, d):
        cands = []
        for o in self.pur_orders:
            if o["status"] != 1 or o["date"] >= d:
                continue
            for it in self.pur_order_items:
                if it["order_id"] != o["id"] or it["qty"] < 3 or it["product_id"] == 15:
                    continue
                have = self.stock.get((o["warehouse_id"], it["product_id"]), [Decimal("0.000")])[0]
                if have >= 3:
                    cands.append((o, it))
        if not cands:
            return
        o, it = self.rnd.choice(cands)
        self.purchase_return(d, o, [(it, Decimal("2"), it["price"])])

    def step_day(self, off):
        d = self.day(off)
        if off > -29 and off % 4 == 0 or off in (-24, -20, -16, -12, -9, -6, -1):
            self.replenish(d, off)
        if off == -14:
            self.tr_void = self.transfer(d, 1, 2, [(4, 4)], remark="门店调拨（随后作废）")
        if off == -13:
            self.void_transfer(d, self.tr_void)
        if off == -12:
            self.vsale = self.sale(d, 3, 1, [(5, 3, D("102.00")), (11, 2, D("49.00"))],
                                   remark="客户临时取消（演示作废）")
        if off == -11:
            self.void_sale(d, self.vsale)
        if off == -10:
            self.transfer(d, 1, 2, [(1, 10), (10, 6), (19, 10)], remark="门店补货调拨")
        if off == -8:
            self.vpur = self.purchase(d, 4, 1, [(15, 6, D("31.00"))], remark="供应商发错货（演示作废）")
        if off == -7:
            self.void_purchase(d, self.vpur)
        if off == -6:
            self.adjust(d, 1, 3, [(14, -2, None)], reason="仓库搬运破损报废")
            self.make_purchase_return(d)
        if off == -5:
            self.adjust(d, 1, 1, [(13, 5, None)], reason="货架清点盘盈")
        if off == -4:
            self.clearance_sale(d)
            self.transfer_draft = self.transfer(d, 1, 2, [(3, 5)], draft=True, remark="待审核调拨（草稿）")
        if off == -3:
            self.neg_adj = self.adjust(d, 1, 5, [(15, -1, None)], reason="样品领用")
            self.check = self.create_check(d, 2, remark="门店仓月度盘点")
            self.check_set_actual(self.check, {1: 1, 2: -1})
        if off == -2:
            self.void_adjust(d, self.neg_adj)
        if off == -1:
            self.purchase(d, 2, 1, [(9, 10, D("47.50"))], draft=True, remark="补货计划（草稿）")
            self.create_check(d, 1, remark="主仓库月度盘点（盘点中）")
        if off == -9:
            self.make_sales_return(d)
        self.daily_sales(d, off)
        if off == -3:
            self.check_audit(d, self.check)
        if off == 0:
            self.sale(d, 4, 1, [(16, 2, D("54.00")), (18, 3, D("12.00"))], draft=True,
                      remark="门店订货（草稿，尚未审核）")

    # ======================================================================
    # 校验与输出
    # ======================================================================
    def verify(self):
        # 1) 库存非负
        for (wh, pid), (q, avg) in self.stock.items():
            if q < 0:
                raise AssertionError("负库存 wh=%s pid=%s qty=%s" % (wh, pid, q))
        # 2) 流水累计 = 库存
        acc = {}
        for f in self.flows:
            key = (f["wh"], f["pid"])
            acc[key] = acc.get(key, Decimal("0.000")) + (f["qty"] if f["direction"] == DIR_IN else -f["qty"])
        for key, v in acc.items():
            if v != self.stock.get(key, [Decimal("0.000")])[0]:
                raise AssertionError("流水与库存不一致 %s: flow=%s stock=%s" % (key, v, self.stock.get(key)))
        # 3) 收付款不超单据总额 & 与单据字段一致
        for o in self.sal_orders:
            if o["received"] > o["total_amount"]:
                raise AssertionError("收款超额 %s" % o["no"])
        for o in self.pur_orders:
            if o["paid"] > o["total_amount"]:
                raise AssertionError("付款超额 %s" % o["no"])
        # 4) 预警统计
        low, high = [], []
        for wh in (1, 2):
            for p in PRODUCTS:
                pid = p[0]
                q = self.stock.get((wh, pid), [Decimal("0.000")])[0]
                if q < PROD[pid]["min"]:
                    low.append((wh, pid, q))
                elif PROD[pid]["max"] > 0 and q > PROD[pid]["max"]:
                    high.append((wh, pid, q))
        print("  flows=%d pur_orders=%d sal_orders=%d payments=%d" %
              (len(self.flows), len(self.pur_orders), len(self.sal_orders), len(self.payments)))
        print("  stock rows=%d low warnings=%d high warnings=%d" % (len(self.stock), len(low), len(high)))
        print("  low sample:", low[:6])
        print("  high sample:", high[:6])

    def emit(self):
        L = []
        A = L.append
        t0 = self.dts(self.day(-29), 8, 0)
        A("-- ============================================================")
        A("-- 轻舟进销存 LightERP - 演示数据")
        A("-- 由 scripts/gen_demo_data.py 生成，基准日期 %s（offset 0 = 今天）" % self.ds(self.base))
        A("-- 覆盖近 30 天：采购入库、销售出库、采购退货、销售退货、库存调整、盘点、调拨、收付款")
        A("-- 库存、流水、单据金额、成本、收付款严格按移动加权平均规则计算，彼此一致")
        A("-- ============================================================")
        A("")
        A("SET NAMES utf8mb4;")
        A("")

        def ins(table, cols, rows):
            A("INSERT INTO %s (%s) VALUES" % (table, ", ".join(cols)))
            A(",\n".join("(" + ", ".join(fmt(c) for c in r) + ")" for r in rows) + ";")
            A("")

        # 分类
        ins("bas_category", ["id", "parent_id", "name", "sort", "status", "create_by", "create_time", "update_by", "update_time"],
            [(c[0], 0, c[1], c[0], 1, 1, t0, 1, t0) for c in CATEGORIES])
        # 商品
        ins("bas_product", ["id", "sku_no", "name", "category_id", "spec", "unit", "barcode", "purchase_price",
                            "sale_price", "min_stock", "max_stock", "status", "remark", "create_by", "create_time",
                            "update_by", "update_time"],
            [(p[0], p[1], p[2], p[3], p[4], p[5], p[6], r4(D(p[7])), r4(D(p[8])), r3(D(p[9])), r3(D(p[10])),
              1, p[11], 1, t0, 1, t0) for p in PRODUCTS])
        # 客户
        ins("bas_customer", ["id", "code", "name", "contact", "phone", "address", "credit_limit", "init_receivable",
                             "status", "create_by", "create_time", "update_by", "update_time"],
            [(c[0], c[1], c[2], c[3], c[4], c[5], D(c[6]), D(c[7]), 1, 1, t0, 1, t0) for c in CUSTOMERS])
        # 供应商
        ins("bas_supplier", ["id", "code", "name", "contact", "phone", "address", "init_payable", "status",
                             "create_by", "create_time", "update_by", "update_time"],
            [(s[0], s[1], s[2], s[3], s[4], s[5], D(s[6]), 1, 1, t0, 1, t0) for s in SUPPLIERS])
        # 仓库（WH001 已在 02_init_data.sql 中插入，这里只追加 WH002）
        ins("bas_warehouse", ["id", "code", "name", "manager", "phone", "address", "is_default", "status",
                              "create_by", "create_time", "update_by", "update_time"],
            [(w[0], w[1], w[2], w[3], w[4], w[5], w[6], 1, 1, t0, 1, t0) for w in WAREHOUSES if w[0] != 1])

        # 采购入库单
        if self.pur_orders:
            ins("pur_order", ["id", "order_no", "supplier_id", "warehouse_id", "order_date", "handler_id", "total_qty",
                              "total_amount", "paid_amount", "status", "remark", "audit_by", "audit_time", "create_by",
                              "create_time", "update_by", "update_time"],
                [(o["id"], o["no"], o["supplier_id"], o["warehouse_id"], o["date"], o["handler_id"], o["total_qty"],
                  o["total_amount"], o["paid"], o["status"], o["remark"], o["audit_by"], o["audit_time"],
                  o["handler_id"], o["create_time"], o["handler_id"], o["audit_time"] or o["create_time"])
                 for o in self.pur_orders])
            ins("pur_order_item", ["id", "order_id", "product_id", "qty", "price", "amount"],
                [(i["id"], i["order_id"], i["product_id"], i["qty"], i["price"], i["amount"])
                 for i in self.pur_order_items])
        if self.pur_returns:
            ins("pur_return", ["id", "return_no", "source_order_id", "supplier_id", "warehouse_id", "return_date",
                               "handler_id", "total_qty", "total_amount", "status", "remark", "audit_by", "audit_time",
                               "create_by", "create_time", "update_by", "update_time"],
                [(r["id"], r["no"], r["source_order_id"], r["supplier_id"], r["warehouse_id"], r["date"],
                  r["handler_id"], r["total_qty"], r["total_amount"], r["status"], r["remark"], r["audit_by"],
                  r["audit_time"], r["handler_id"], r["create_time"], r["handler_id"], r["audit_time"])
                 for r in self.pur_returns])
            ins("pur_return_item", ["id", "return_id", "source_item_id", "product_id", "qty", "price", "amount",
                                    "cost_price", "cost_amount"],
                [(i["id"], i["return_id"], i["source_item_id"], i["product_id"], i["qty"], i["price"],
                  i["amount"], i["cost_price"], i["cost_amount"]) for i in self.pur_return_items])

        # 销售出库单
        if self.sal_orders:
            ins("sal_order", ["id", "order_no", "customer_id", "warehouse_id", "order_date", "salesperson_id",
                              "total_qty", "total_amount", "received_amount", "status", "remark", "audit_by",
                              "audit_time", "create_by", "create_time", "update_by", "update_time"],
                [(o["id"], o["no"], o["customer_id"], o["warehouse_id"], o["date"], o["salesperson_id"],
                  o["total_qty"], o["total_amount"], o["received"], o["status"], o["remark"], o["audit_by"],
                  o["audit_time"], o["salesperson_id"], o["create_time"], o["salesperson_id"],
                  o["audit_time"] or o["create_time"]) for o in self.sal_orders])
            ins("sal_order_item", ["id", "order_id", "product_id", "qty", "price", "amount", "cost_price",
                                   "cost_amount"],
                [(i["id"], i["order_id"], i["product_id"], i["qty"], i["price"], i["amount"], i["cost_price"],
                  i["cost_amount"]) for i in self.sal_order_items])
        if self.sal_returns:
            ins("sal_return", ["id", "return_no", "source_order_id", "customer_id", "warehouse_id", "return_date",
                               "salesperson_id", "total_qty", "total_amount", "status", "remark", "audit_by",
                               "audit_time", "create_by", "create_time", "update_by", "update_time"],
                [(r["id"], r["no"], r["source_order_id"], r["customer_id"], r["warehouse_id"], r["date"],
                  r["salesperson_id"], r["total_qty"], r["total_amount"], r["status"], r["remark"], r["audit_by"],
                  r["audit_time"], r["salesperson_id"], r["create_time"], r["salesperson_id"], r["audit_time"])
                 for r in self.sal_returns])
            ins("sal_return_item", ["id", "return_id", "source_item_id", "product_id", "qty", "price", "amount",
                                    "cost_price", "cost_amount"],
                [(i["id"], i["return_id"], i["source_item_id"], i["product_id"], i["qty"], i["price"],
                  i["amount"], i["cost_price"], i["cost_amount"]) for i in self.sal_return_items])

        # 收付款
        if self.payments:
            ins("fin_payment", ["id", "payment_no", "type", "source_order_id", "source_order_no", "partner_id",
                                "partner_name", "amount", "pay_date", "method", "remark", "create_by", "create_time"],
                [(p["id"], p["no"], p["type"], p["order_id"], p["order_no"], p["partner_id"], p["partner_name"],
                  p["amount"], p["date"], p["method"], p["remark"], p["user_id"], p["create_time"])
                 for p in self.payments])

        # 库存调整单
        if self.adjusts:
            ins("inv_adjust", ["id", "adjust_no", "warehouse_id", "adjust_type", "reason", "status", "remark",
                               "audit_by", "audit_time", "create_by", "create_time", "update_by", "update_time"],
                [(a["id"], a["no"], a["warehouse_id"], a["adjust_type"], a["reason"], a["status"], a["remark"],
                  a["audit_by"], a["audit_time"], 4, a["create_time"], 4, a["audit_time"] or a["create_time"])
                 for a in self.adjusts])
            ins("inv_adjust_item", ["id", "adjust_id", "product_id", "qty", "price", "amount"],
                [(i["id"], i["adjust_id"], i["product_id"], i["qty"], i["price"], i["amount"])
                 for i in self.adjust_items])

        # 库存盘点单
        if self.checks:
            ins("inv_check", ["id", "check_no", "warehouse_id", "check_date", "status", "remark", "audit_by",
                              "audit_time", "create_by", "create_time", "update_by", "update_time"],
                [(c["id"], c["no"], c["warehouse_id"], c["date"], c["status"], c["remark"], c["audit_by"],
                  c["audit_time"], 4, c["create_time"], 4, c["audit_time"] or c["create_time"])
                 for c in self.checks])
            ins("inv_check_item", ["id", "check_id", "product_id", "book_qty", "actual_qty", "diff_qty",
                                   "cost_price"],
                [(i["id"], i["check_id"], i["product_id"], i["book_qty"], i["actual_qty"], i["diff_qty"],
                  i["cost_price"]) for i in self.check_items])

        # 库存调拨单
        if self.transfers:
            ins("inv_transfer", ["id", "transfer_no", "from_warehouse_id", "to_warehouse_id", "transfer_date",
                                 "status", "remark", "audit_by", "audit_time", "create_by", "create_time",
                                 "update_by", "update_time"],
                [(t["id"], t["no"], t["from_wh"], t["to_wh"], t["date"], t["status"], t["remark"], t["audit_by"],
                  t["audit_time"], 4, t["create_time"], 4, t["audit_time"] or t["create_time"])
                 for t in self.transfers])
            ins("inv_transfer_item", ["id", "transfer_id", "product_id", "qty", "cost_price"],
                [(i["id"], i["transfer_id"], i["product_id"], i["qty"], i["cost_price"])
                 for i in self.transfer_items])

        # 库存流水
        ins("inv_flow", ["id", "warehouse_id", "product_id", "biz_type", "biz_id", "biz_no", "biz_date",
                         "direction", "quantity", "price", "amount", "before_qty", "after_qty", "oper_id",
                         "oper_name", "oper_time", "remark"],
            [(f["id"], f["wh"], f["pid"], f["biz_type"], f["biz_id"], f["biz_no"], f["biz_date"], f["direction"],
              f["qty"], f["price"], f["amount"], f["before"], f["after"], f["oper_id"], f["oper_name"],
              f["oper_time"], f["remark"]) for f in self.flows])

        # 库存结存
        last_time = {}
        for f in self.flows:
            last_time[(f["wh"], f["pid"])] = f["oper_time"]
        stock_rows = []
        sid = 0
        for (wh, pid), (q, avg) in sorted(self.stock.items()):
            sid += 1
            stock_rows.append((sid, wh, pid, q, avg, last_time.get((wh, pid), t0)))
        ins("inv_stock", ["id", "warehouse_id", "product_id", "quantity", "avg_cost", "update_time"], stock_rows)

        self.out_path.write_text("\n".join(L), encoding="utf-8")
        print("  written:", self.out_path, "size=%.1f KB" % (self.out_path.stat().st_size / 1024.0))

    def run(self):
        self.step_initial()
        for off in range(-28, 1):
            self.step_day(off)
        self.verify()
        self.emit()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--date", default=dt.date.today().strftime("%Y-%m-%d"))
    ap.add_argument("--out", default=str(Path(__file__).resolve().parent.parent / "sql" / "03_demo_data.sql"))
    args = ap.parse_args()
    base = dt.date.fromisoformat(args.date)
    print("generate demo data, base date =", base)
    DemoBuilder(base, Path(args.out)).run()


if __name__ == "__main__":
    main()
