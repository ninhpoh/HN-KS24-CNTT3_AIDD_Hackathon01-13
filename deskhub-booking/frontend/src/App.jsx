import { useEffect, useState } from "react";
import {
  checkInBooking,
  checkoutBooking,
  createBooking,
  extendBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchHealth,
  fetchMonthlyReport,
  fetchZones,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const ZONE_TYPE_LABELS = {
  OPEN: "OPEN",
  QUIET: "QUIET",
  PRIVATE: "PRIVATE",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

function estimateExtensionFee(dailyRate, rawDays) {
  const days = Number(rawDays);
  if (!Number.isInteger(days) || days < 1 || days > 10 || !dailyRate) {
    return null;
  }
  const fullDays = Math.min(days, 5);
  const discountedDays = Math.max(0, days - 5);
  return fullDays * dailyRate + discountedDays * Math.round(dailyRate * 0.7);
}

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);
  const [extendTarget, setExtendTarget] = useState(null);
  const [extraDaysInput, setExtraDaysInput] = useState("1");
  const [detailData, setDetailData] = useState(null);
  const [checkoutTarget, setCheckoutTarget] = useState(null);
  const [cardReturned, setCardReturned] = useState(true);
  const [checkoutResult, setCheckoutResult] = useState(null);
  const [reportMonth, setReportMonth] = useState("");
  const [monthlyReport, setMonthlyReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
      return healthData.today;
    } catch (err) {
      setBanner({ type: "err", text: err.message });
      return null;
    }
  }

  useEffect(() => {
    refreshList().then((sysToday) => {
      if (sysToday) {
        const defaultMonth = sysToday.slice(0, 7);
        setReportMonth(defaultMonth);
        fetchMonthlyReport(defaultMonth)
          .then((data) => setMonthlyReport(data))
          .catch((err) => setBanner({ type: "err", text: err.message }));
      }
    });
    fetchZones()
      .then((data) => setZones(data.zones))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(id) {
    try {
      const data = await checkInBooking(id);
      setBanner({ type: "ok", text: `Đã check-in đơn #${data.booking.id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtendForm(booking) {
    setExtendTarget(booking);
    setExtraDaysInput("1");
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendTarget) return;
    const parsed = extraDaysInput.trim() === "" ? null : Number(extraDaysInput);
    try {
      const data = await extendBooking(extendTarget.id, parsed);
      setBanner({
        type: "ok",
        text: `Đã gia hạn đơn #${data.booking.id} thêm ${parsed} ngày · Phí gia hạn: ${money(data.fee)}`,
      });
      setExtendTarget(null);
      if (detailData && detailData.booking.id === data.booking.id) {
        setDetailData({ booking: data.booking, history: data.history });
      }
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewDetail(id) {
    try {
      const data = await fetchBookingDetail(id);
      setDetailData(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCheckoutForm(booking) {
    setCheckoutTarget(booking);
    setCardReturned(true);
    setCheckoutResult(null);
  }

  async function handleCheckoutSubmit(event) {
    event.preventDefault();
    if (!checkoutTarget) return;
    try {
      const data = await checkoutBooking(checkoutTarget.id, cardReturned);
      const b = data.booking;
      setCheckoutResult(b);
      setCheckoutTarget(null);
      const summary =
        b.extraCharge > 0
          ? `Thu thêm: ${money(b.extraCharge)}`
          : `Hoàn cọc: ${money(b.refundAmount)}`;
      setBanner({
        type: "ok",
        text: `Đã trả chỗ đơn #${b.id} · Phạt quá hạn: ${money(b.overstayFee)} · Phí thẻ: ${money(b.cardFee)} · ${summary}`,
      });
      await refreshList();
      if (reportMonth) {
        fetchMonthlyReport(reportMonth)
          .then((rep) => setMonthlyReport(rep))
          .catch(() => {});
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport(event) {
    event.preventDefault();
    try {
      const data = await fetchMonthlyReport(reportMonth);
      setMonthlyReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            {Object.entries(ZONE_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khu</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.zone?.name}</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>{money(booking.deposit)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td>
                  <div className="action-group">
                    {booking.status === "RESERVED" && (
                      <button type="button" onClick={() => handleCheckIn(booking.id)}>
                        Check-in
                      </button>
                    )}
                    {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                      <button type="button" onClick={() => openExtendForm(booking)}>
                        Gia hạn
                      </button>
                    )}
                    {booking.status === "ACTIVE" && (
                      <button type="button" onClick={() => openCheckoutForm(booking)}>
                        Trả chỗ
                      </button>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewDetail(booking.id)}>
                      Chi tiết
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {extendTarget && (
        <div className="card">
          <div className="panel-header">
            <h3>
              Gia hạn đơn #{extendTarget.id} · {extendTarget.customerName} ({extendTarget.zone?.name})
            </h3>
            <button type="button" className="secondary" onClick={() => setExtendTarget(null)}>
              Đóng
            </button>
          </div>
          <form className="inline-form" onSubmit={handleExtendSubmit}>
            <label>
              Số ngày gia hạn (1–10){" "}
              <input
                type="number"
                value={extraDaysInput}
                onChange={(e) => setExtraDaysInput(e.target.value)}
              />
            </label>
            <span>
              Phí dự kiến:{" "}
              <strong>
                {(() => {
                  const est = estimateExtensionFee(extendTarget.zone?.dailyRate, extraDaysInput);
                  return est !== null ? money(est) : "Không hợp lệ";
                })()}
              </strong>
            </span>
            <button type="submit">Xác nhận gia hạn</button>
          </form>
        </div>
      )}

      {checkoutTarget && (
        <div className="card">
          <div className="panel-header">
            <h3>
              Trả chỗ đơn #{checkoutTarget.id} · {checkoutTarget.customerName} ({checkoutTarget.zone?.name})
            </h3>
            <button type="button" className="secondary" onClick={() => setCheckoutTarget(null)}>
              Đóng
            </button>
          </div>
          <form className="inline-form" onSubmit={handleCheckoutSubmit}>
            <label>
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturned === true}
                onChange={() => setCardReturned(true)}
              />{" "}
              Khách trả thẻ (0 VND)
            </label>
            <label>
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturned === false}
                onChange={() => setCardReturned(false)}
              />{" "}
              Khách mất thẻ (200.000 VND)
            </label>
            <button type="submit">Xác nhận trả chỗ</button>
          </form>
        </div>
      )}

      {checkoutResult && (
        <div className="card">
          <div className="panel-header">
            <h3>Kết quả trả chỗ đơn #{checkoutResult.id}</h3>
            <button type="button" className="secondary" onClick={() => setCheckoutResult(null)}>
              Đóng
            </button>
          </div>
          <div className="detail-grid">
            <div><strong>Ngày trả chỗ:</strong> {checkoutResult.checkoutDate}</div>
            <div><strong>Phạt quá hạn:</strong> {money(checkoutResult.overstayFee)}</div>
            <div><strong>Phí mất thẻ:</strong> {money(checkoutResult.cardFee)}</div>
            <div><strong>Tiền cọc:</strong> {money(checkoutResult.deposit)}</div>
            <div><strong>Hoàn cọc:</strong> {money(checkoutResult.refundAmount)}</div>
            <div><strong>Thu thêm:</strong> {money(checkoutResult.extraCharge)}</div>
          </div>
        </div>
      )}

      {detailData && (
        <div className="card">
          <div className="panel-header">
            <h3>Chi tiết đơn #{detailData.booking.id}</h3>
            <button type="button" className="secondary" onClick={() => setDetailData(null)}>
              Đóng
            </button>
          </div>
          <div className="detail-grid">
            <div><strong>Khách:</strong> {detailData.booking.customerName}</div>
            <div><strong>Khu:</strong> {detailData.booking.zone?.name}</div>
            <div><strong>Trạng thái:</strong> {STATUS_LABELS[detailData.booking.status] || detailData.booking.status}</div>
            <div><strong>Thời gian:</strong> {detailData.booking.startDate} → {detailData.booking.endDate}</div>
            <div><strong>Số lần gia hạn:</strong> {detailData.booking.extensionCount} / 3</div>
            <div><strong>Tổng phí gia hạn:</strong> {money(detailData.booking.extensionFee)}</div>
          </div>
          <h4>Lịch sử gia hạn</h4>
          {detailData.history.length === 0 ? (
            <div className="meta">Chưa có lịch sử gia hạn.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Ngày kết thúc cũ</th><th>Ngày kết thúc mới</th><th>Số ngày thêm</th><th>Phí gia hạn</th><th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {detailData.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>{item.extraDays}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.createdAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="panel-header">
          <h3>Báo cáo tháng</h3>
          <form className="inline-form" onSubmit={handleLoadReport}>
            <label>
              Tháng{" "}
              <input
                type="month"
                value={reportMonth}
                onChange={(e) => setReportMonth(e.target.value)}
              />
            </label>
            <button type="submit">Xem báo cáo</button>
          </form>
        </div>
        {monthlyReport && (
          <>
            <div className="detail-grid">
              <div><strong>Tháng:</strong> {monthlyReport.month}</div>
              <div><strong>Tổng số đơn hoàn tất:</strong> {monthlyReport.totalBookings}</div>
              <div><strong>Tổng doanh thu:</strong> {money(monthlyReport.totalRevenue)}</div>
            </div>
            <table>
              <thead>
                <tr>
                  <th>Loại khu</th><th>Số đơn</th><th>Doanh thu</th>
                </tr>
              </thead>
              <tbody>
                {monthlyReport.byZoneType.map((row) => (
                  <tr key={row.zoneType}>
                    <td>{row.zoneType}</td>
                    <td>{row.bookingCount}</td>
                    <td>{money(row.revenue)}</td>
                  </tr>
                ))}
                <tr>
                  <td><strong>Tổng cộng</strong></td>
                  <td><strong>{monthlyReport.totalBookings}</strong></td>
                  <td><strong>{money(monthlyReport.totalRevenue)}</strong></td>
                </tr>
              </tbody>
            </table>
          </>
        )}
      </div>
    </div>
  );
}
