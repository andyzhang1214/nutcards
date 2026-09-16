/** 「赏金」页：赏金任务 / 我的赏金 / 赏金排行榜（按周/月/年，按标签分组） */
const store = require('../../utils/store.js');

const PERIODS = [
  { key: 'WEEK', label: '周' },
  { key: 'MONTH', label: '月' },
  { key: 'YEAR', label: '年' },
  { key: 'ALL', label: '全部' }
];

Page({
  data: {
    tasks: [],        // 赏金任务
    myBounties: [],   // 我的赏金
    leaderboard: [],  // 排行榜（按标签分组）
    loading: true,
    loggedIn: false,
    period: 'ALL',
    periods: PERIODS
  },
  onShow() {
    this.loadAll();
  },
  onPullDownRefresh() {
    this.loadAll(true).then(() => wx.stopPullDownRefresh());
  },
  loadAll(force) {
    this.setData({ loading: true });
    const tasks = store.fetchBountyTasks(force ? { force: true } : undefined);
    const board = store.fetchBountyLeaderboard(this.data.period, force ? { force: true } : undefined);
    const loggedIn = !!store.getToken();
    const mine = loggedIn ? store.fetchMyBounties().catch(() => []) : Promise.resolve([]);
    return Promise.all([tasks, board, mine]).then(([t, b, m]) => {
      this.setData({
        tasks: t,
        leaderboard: b,
        myBounties: m,
        loggedIn: loggedIn,
        loading: false
      });
    });
  },
  /** 切换排行榜时间范围（周/月/年/全部） */
  switchPeriod(e) {
    const period = e.currentTarget.dataset.period;
    if (!period || period === this.data.period) return;
    this.setData({ period: period, loading: true });
    store.fetchBountyLeaderboard(period).then((b) => {
      this.setData({ leaderboard: b, loading: false });
    }).catch(() => {
      this.setData({ leaderboard: [], loading: false });
    });
  }
});