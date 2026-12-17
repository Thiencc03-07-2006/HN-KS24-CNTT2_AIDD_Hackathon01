import { useEffect, useState } from "react";
import {
  cancelStay,
  completeStay,
  createStay,
  fetchDailyReport,
  fetchHealth,
  fetchRescheduleHistory,
  fetchStays,
  rescheduleStay,
} from "./api";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

function formatVnd(value) {
  if (value === null || value === undefined) {
    return "-";
  }
  return `${new Intl.NumberFormat("vi-VN").format(value)} đ`;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [loadingStays, setLoadingStays] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const [form, setForm] = useState(INITIAL_FORM);
  const [statusFilter, setStatusFilter] = useState("");
  const [petNameFilter, setPetNameFilter] = useState("");

  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState("");

  const [completeTarget, setCompleteTarget] = useState(null);
  const [loyaltyCode, setLoyaltyCode] = useState("");

  const [historyTarget, setHistoryTarget] = useState(null);
  const [historyItems, setHistoryItems] = useState([]);
  const [loadingHistory, setLoadingHistory] = useState(false);

  const [reportDate, setReportDate] = useState("2026-12-26");
  const [report, setReport] = useState(null);
  const [loadingReport, setLoadingReport] = useState(false);

  const [banner, setBanner] = useState(null);

  async function loadStays(filters = { petName: petNameFilter, status: statusFilter }) {
    setLoadingStays(true);
    try {
      const data = await fetchStays(filters);
      setStays(Array.isArray(data) ? data : []);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setLoadingStays(false);
    }
  }

  async function loadReport(targetDate = reportDate) {
    setLoadingReport(true);
    try {
      const data = await fetchDailyReport(targetDate);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setLoadingReport(false);
    }
  }

  useEffect(() => {
    fetchHealth()
      .then((data) => setToday(data.today || "2026-12-20"))
      .catch(() => setBanner({ type: "err", text: "Chưa kết nối được Backend tại cổng 8080." }));
    loadStays({ petName: "", status: "" });
    loadReport("2026-12-26");
  }, []);

  async function handleCreateStay(e) {
    e.preventDefault();
    const trimmedPet = form.petName.trim();
    const trimmedOwner = form.ownerName.trim();
    const nightsNum = Number(form.nights);
    if (!trimmedPet || !trimmedOwner) {
      setBanner({ type: "err", text: "Tên thú cưng và tên chủ nuôi không được để trống." });
      return;
    }
    if (!Number.isInteger(nightsNum) || nightsNum < 1 || nightsNum > 30) {
      setBanner({ type: "err", text: "Số đêm phải là số nguyên từ 1 đến 30." });
      return;
    }
    setSubmitting(true);
    try {
      const created = await createStay({
        petName: trimmedPet,
        ownerName: trimmedOwner,
        kennelType: form.kennelType,
        checkInDate: form.checkInDate,
        nights: nightsNum,
      });
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} (${created.petName}) — Tổng tiền ${formatVnd(created.totalPrice)}.`,
      });
      setForm(INITIAL_FORM);
      await loadStays();
      if (report) {
        await loadReport();
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setSubmitting(false);
    }
  }

  async function handleCancel(stay) {
    if (!window.confirm(`Xác nhận hủy đơn #${stay.id} (${stay.petName})?`)) {
      return;
    }
    setSubmitting(true);
    try {
      await cancelStay(stay.id);
      setBanner({ type: "ok", text: `Đã hủy đơn #${stay.id} (${stay.petName}).` });
      await loadStays();
      if (report) {
        await loadReport();
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setSubmitting(false);
    }
  }

  async function handleRescheduleSubmit(e) {
    e.preventDefault();
    if (!rescheduleTarget) {
      return;
    }
    setSubmitting(true);
    try {
      const res = await rescheduleStay(rescheduleTarget.id, rescheduleDate);
      setBanner({
        type: "ok",
        text: `Đã đổi lịch đơn #${res.stay.id} sang ${res.stay.checkInDate}. Phí lần này: ${formatVnd(res.fee)} (tổng phí: ${formatVnd(res.stay.totalFee)}).`,
      });
      setHistoryTarget(res.stay);
      setHistoryItems(res.history || []);
      setRescheduleTarget(null);
      setRescheduleDate("");
      await loadStays();
      if (report) {
        await loadReport();
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setSubmitting(false);
    }
  }

  async function handleOpenHistory(stay) {
    setHistoryTarget(stay);
    setLoadingHistory(true);
    try {
      const items = await fetchRescheduleHistory(stay.id);
      setHistoryItems(Array.isArray(items) ? items : []);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
      setHistoryItems([]);
    } finally {
      setLoadingHistory(false);
    }
  }

  async function handleCompleteSubmit(e) {
    e.preventDefault();
    if (!completeTarget) {
      return;
    }
    if (
      !window.confirm(
        `Xác nhận hoàn tất thanh toán đơn #${completeTarget.id} (${completeTarget.petName})?`
      )
    ) {
      return;
    }
    setSubmitting(true);
    try {
      const completed = await completeStay(completeTarget.id, loyaltyCode);
      setBanner({
        type: "ok",
        text: `Đã hoàn tất đơn #${completed.id}. Giảm giá: ${formatVnd(completed.discount)} — Thực thu: ${formatVnd(completed.finalAmount)}.`,
      });
      setCompleteTarget(null);
      setLoyaltyCode("");
      await loadStays();
      if (report) {
        await loadReport();
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreateStay}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit" disabled={submitting}>
            {submitting ? "Đang xử lý..." : "Đặt lịch"}
          </button>
        </form>
      </div>

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <div className="filter-row">
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="button" onClick={() => loadStays()}>
            Lọc
          </button>
          <button
            type="button"
            className="secondary"
            onClick={() => {
              setPetNameFilter("");
              setStatusFilter("");
              loadStays({ petName: "", status: "" });
            }}
          >
            Đặt lại
          </button>
        </div>

        {loadingStays ? (
          <div className="muted">Đang tải danh sách đơn...</div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Thú cưng</th>
                  <th>Chủ nuôi</th>
                  <th>Chuồng</th>
                  <th>Ngày nhận</th>
                  <th>Số đêm</th>
                  <th>Tổng tiền</th>
                  <th>Phí đổi</th>
                  <th>Giảm giá</th>
                  <th>Thực thu</th>
                  <th>Đổi lịch</th>
                  <th>Trạng thái</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {stays.length === 0 ? (
                  <tr>
                    <td colSpan="13">Không có đơn lưu trú nào phù hợp.</td>
                  </tr>
                ) : (
                  stays.map((stay) => (
                    <tr key={stay.id}>
                      <td>{stay.id}</td>
                      <td>{stay.petName}</td>
                      <td>{stay.ownerName}</td>
                      <td>{stay.kennelType}</td>
                      <td>{stay.checkInDate}</td>
                      <td>{stay.nights}</td>
                      <td>{formatVnd(stay.totalPrice)}</td>
                      <td>{formatVnd(stay.totalFee || 0)}</td>
                      <td>{formatVnd(stay.discount || 0)}</td>
                      <td>{formatVnd(stay.finalAmount)}</td>
                      <td>{stay.rescheduleCount || 0}/2</td>
                      <td>
                        <span className={`badge badge-${stay.status}`}>{stay.status}</span>
                      </td>
                      <td>
                        <div className="action-group">
                          {stay.status === "BOOKED" && (
                            <>
                              <button
                                type="button"
                                className="secondary"
                                disabled={submitting || (stay.rescheduleCount || 0) >= 2}
                                onClick={() => {
                                  setCompleteTarget(null);
                                  setRescheduleTarget(stay);
                                  setRescheduleDate(stay.checkInDate);
                                }}
                              >
                                Đổi lịch
                              </button>
                              <button
                                type="button"
                                disabled={submitting}
                                onClick={() => {
                                  setRescheduleTarget(null);
                                  setCompleteTarget(stay);
                                  setLoyaltyCode("");
                                }}
                              >
                                Hoàn tất
                              </button>
                              <button
                                type="button"
                                className="secondary"
                                disabled={submitting}
                                onClick={() => handleCancel(stay)}
                              >
                                Hủy
                              </button>
                            </>
                          )}
                          <button
                            type="button"
                            className="secondary"
                            onClick={() => handleOpenHistory(stay)}
                          >
                            Lịch sử
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        )}

        {rescheduleTarget && (
          <form className="inline-panel" onSubmit={handleRescheduleSubmit}>
            <strong>
              Đổi lịch đơn #{rescheduleTarget.id} ({rescheduleTarget.petName} — ngày hiện tại:{" "}
              {rescheduleTarget.checkInDate}, đã đổi {rescheduleTarget.rescheduleCount || 0}/2 lần)
            </strong>
            <div className="filter-row" style={{ marginTop: 8, marginBottom: 0 }}>
              <input
                type="date"
                value={rescheduleDate}
                onChange={(e) => setRescheduleDate(e.target.value)}
                required
              />
              <button type="submit" disabled={submitting}>
                Xác nhận đổi lịch
              </button>
              <button
                type="button"
                className="secondary"
                onClick={() => setRescheduleTarget(null)}
              >
                Đóng
              </button>
            </div>
          </form>
        )}

        {completeTarget && (
          <form className="inline-panel" onSubmit={handleCompleteSubmit}>
            <strong>
              Hoàn tất đơn #{completeTarget.id} ({completeTarget.petName} — giá gốc{" "}
              {formatVnd(completeTarget.totalPrice)}, phí đổi{" "}
              {formatVnd(completeTarget.totalFee || 0)})
            </strong>
            <div className="filter-row" style={{ marginTop: 8, marginBottom: 0 }}>
              <input
                placeholder="Mã ưu đãi (tùy chọn, VD: PAW10)"
                value={loyaltyCode}
                onChange={(e) => setLoyaltyCode(e.target.value)}
              />
              <button type="submit" disabled={submitting}>
                Chốt thanh toán
              </button>
              <button
                type="button"
                className="secondary"
                onClick={() => setCompleteTarget(null)}
              >
                Đóng
              </button>
            </div>
          </form>
        )}

        {historyTarget && (
          <div className="inline-panel">
            <div className="panel-header">
              <strong>
                Lịch sử đổi lịch đơn #{historyTarget.id} ({historyTarget.petName})
              </strong>
              <button
                type="button"
                className="secondary"
                onClick={() => {
                  setHistoryTarget(null);
                  setHistoryItems([]);
                }}
              >
                Đóng
              </button>
            </div>
            {loadingHistory ? (
              <div className="muted">Đang tải lịch sử...</div>
            ) : historyItems.length === 0 ? (
              <div className="muted">Đơn này chưa có lần đổi lịch nào.</div>
            ) : (
              <table>
                <thead>
                  <tr>
                    <th>Lần</th>
                    <th>Ngày cũ</th>
                    <th>Ngày mới</th>
                    <th>Báo trước (ngày)</th>
                    <th>Phí đổi</th>
                    <th>Ngày thực hiện</th>
                  </tr>
                </thead>
                <tbody>
                  {historyItems.map((item, idx) => (
                    <tr key={item.id}>
                      <td>{idx + 1}</td>
                      <td>{item.oldCheckInDate}</td>
                      <td>{item.newCheckInDate}</td>
                      <td>{item.daysInAdvance}</td>
                      <td>{formatVnd(item.fee)}</td>
                      <td>{item.performedAt}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}
      </div>

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <div className="filter-row">
          <input type="date" value={reportDate} onChange={(e) => setReportDate(e.target.value)} />
          <button type="button" disabled={loadingReport} onClick={() => loadReport()}>
            {loadingReport ? "Đang tải..." : "Xem báo cáo"}
          </button>
        </div>

        {report && (
          <div className="report-grid">
            <div className="report-box">
              <h4>Công suất ngày {report.reportDate}</h4>
              <p>
                Chuồng SMALL (BOOKED):{" "}
                <strong>
                  {report.capacity.SMALL.bookedCount}/{report.capacity.SMALL.capacity}
                </strong>{" "}
                (còn trống: {report.capacity.SMALL.availableCount})
              </p>
              <p>
                Chuồng LARGE (BOOKED):{" "}
                <strong>
                  {report.capacity.LARGE.bookedCount}/{report.capacity.LARGE.capacity}
                </strong>{" "}
                (còn trống: {report.capacity.LARGE.availableCount})
              </p>
            </div>
            <div className="report-box">
              <h4>Doanh thu đơn COMPLETED</h4>
              <p>
                Số đơn hoàn tất: <strong>{report.revenue.completedCount}</strong>
              </p>
              <p>
                Doanh thu gốc: <strong>{formatVnd(report.revenue.totalOriginalRevenue)}</strong>
              </p>
              <p>
                Tổng phí đổi lịch: <strong>{formatVnd(report.revenue.totalRescheduleFee)}</strong>
              </p>
              <p>
                Tổng giảm giá: <strong>{formatVnd(report.revenue.totalDiscount)}</strong>
              </p>
              <p>
                Doanh thu thực thu: <strong>{formatVnd(report.revenue.totalRevenue)}</strong>
              </p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
