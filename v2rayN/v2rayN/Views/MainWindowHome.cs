using System.Windows.Controls;
using System.Windows.Media;
using v2rayN.Converters;

namespace v2rayN.Views;

/// <summary>
/// v2rayNG X home / servers / settings shell (models 1+3).
/// All actions reuse the existing view-model commands and services:
/// connection state = system-proxy mode + TUN (the core always runs for the
/// active server, exactly like upstream v2rayN), routing via SelectedRouting,
/// server activation via ProfilesViewModel.SetDefaultServer, delay test via
/// FastRealPingCmd, statistics via AppEvents.DispatcherStatisticsRequested.
/// </summary>
public partial class MainWindow
{
    private DispatcherTimer? _xTimer;
    private DateTime? _xConnectedSince;
    private bool _xSyncing;
    private bool _xBestRunning;

    private static readonly Brush XAccentBrush = new SolidColorBrush(Color.FromRgb(0x2E, 0xCC, 0x8F));
    private static readonly Brush XDimBrush = new SolidColorBrush(Color.FromRgb(0x5E, 0x7A, 0x6B));
    private static readonly Brush XNavActive = new SolidColorBrush(Color.FromRgb(0x1A, 0x46, 0x32));
    private static readonly Brush XNavIdle = Brushes.Transparent;

    private void InitXShell()
    {
        btnNavHome.Click += (_, _) => ShowXPanel(0);
        btnNavServers.Click += (_, _) => ShowXPanel(1);
        btnNavSettings.Click += (_, _) => ShowXPanel(2);
        ShowXPanel(0);

        btnConnect.Click += async (_, _) => await ToggleConnectionAsync();
        btnBestServer.Click += async (_, _) => await BestServerAsync();
        togDataSaver.Click += (_, _) => ToggleDataSaver();

        // Servers
        lstServers.SelectionChanged += async (_, _) => await ServerCardSelectedAsync();
        cmbGroups.SelectionChanged += (_, _) =>
        {
            if (!_xSyncing && ViewModel != null && cmbGroups.SelectedItem is SubItem sub)
            {
                ViewModel.ProfilesViewModel.SelectedSub = sub;
            }
        };
        txtSearch.KeyDown += async (_, e) =>
        {
            if (e.Key == Key.Enter && ViewModel != null)
            {
                ViewModel.ProfilesViewModel.ServerFilter = txtSearch.Text;
                await ViewModel.ProfilesViewModel.RefreshServers();
            }
        };
        btnRefreshSub.Click += (_, _) => Exec(ViewModel?.SubGroupUpdateCmd);
        btnPingAll.Click += (_, _) => Exec(ViewModel?.ProfilesViewModel.FastRealPingCmd);
        btnSortPing.Click += (_, _) => Exec(ViewModel?.ProfilesViewModel.SortServerResultCmd);
        btnAddClipboard.Click += (_, _) => Exec(ViewModel?.AddServerViaClipboardCmd);
        btnSubSetting2.Click += (_, _) => Exec(ViewModel?.SubSettingCmd);
        btnEditServer.Click += (_, _) => Exec(ViewModel?.ProfilesViewModel.EditServerCmd);
        btnRemoveServer.Click += (_, _) => Exec(ViewModel?.ProfilesViewModel.RemoveServerCmd);
        togAdvanced.Click += (_, _) =>
            borderAdvanced.Visibility = togAdvanced.IsChecked == true ? Visibility.Visible : Visibility.Collapsed;

        // Settings
        btnProxySet.Click += (_, _) => Exec(ViewModel?.StatusBarViewModel.SystemProxySetCmd);
        btnProxyClear.Click += (_, _) => Exec(ViewModel?.StatusBarViewModel.SystemProxyClearCmd);
        btnProxyPac.Click += (_, _) => Exec(ViewModel?.StatusBarViewModel.SystemProxyPacCmd);
        btnProxyNothing.Click += (_, _) => Exec(ViewModel?.StatusBarViewModel.SystemProxyNothingCmd);
        togTunSettings.Click += (_, _) =>
        {
            if (ViewModel != null)
            {
                ViewModel.StatusBarViewModel.EnableTun = togTunSettings.IsChecked == true;
            }
        };
        cmbRoutingSettings.SelectionChanged += (_, _) =>
        {
            if (!_xSyncing && ViewModel != null && cmbRoutingSettings.SelectedItem is RoutingItem item)
            {
                ViewModel.StatusBarViewModel.SelectedRouting = item;
            }
        };
        btnOptSetting.Click += (_, _) => Exec(ViewModel?.OptionSettingCmd);
        btnRoutingSetting.Click += (_, _) => Exec(ViewModel?.RoutingSettingCmd);
        btnDnsSetting.Click += (_, _) => Exec(ViewModel?.DNSSettingCmd);
        btnSubSetting3.Click += (_, _) => Exec(ViewModel?.SubSettingCmd);
        btnHotkey.Click += (_, _) => Exec(ViewModel?.GlobalHotkeySettingCmd);
        btnTemplate.Click += (_, _) => Exec(ViewModel?.FullConfigTemplateCmd);
        btnCheckUpdate2.Click += (_, _) => MenuCheckUpdate_Click(btnCheckUpdate2, new RoutedEventArgs());
        btnBackup2.Click += (_, _) => MenuBackupAndRestore_Click(btnBackup2, new RoutedEventArgs());
        btnRebootAdmin.Click += (_, _) => Exec(ViewModel?.RebootAsAdminCmd);
        btnOpenFolder.Click += (_, _) => Exec(ViewModel?.OpenTheFileLocationCmd);
        btnClearStats.Click += (_, _) => Exec(ViewModel?.ClearServerStatisticsCmd);
        btnReload2.Click += (_, _) => Exec(ViewModel?.ReloadCmd);
        btnPresetIran.Click += (_, _) => Exec(ViewModel?.RegionalPresetIranCmd);
        btnPresetDefault.Click += (_, _) => Exec(ViewModel?.RegionalPresetDefaultCmd);
        btnPresetRussia.Click += (_, _) => Exec(ViewModel?.RegionalPresetRussiaCmd);

        // Real traffic statistics (today totals + live speed) from the core.
        AppEvents.DispatcherStatisticsRequested
            .AsObservable()
            .ObserveOn(RxSchedulers.MainThreadScheduler)
            .Subscribe(OnStatistics);

        _xTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(1) };
        _xTimer.Tick += (_, _) => RefreshXHome();
        _xTimer.Start();
        RefreshXHome();
    }

    private static void Exec(System.Windows.Input.ICommand? cmd)
    {
        if (cmd != null && cmd.CanExecute(null))
        {
            cmd.Execute(null);
        }
    }

    private void ShowXPanel(int index)
    {
        panelHome.Visibility = index == 0 ? Visibility.Visible : Visibility.Collapsed;
        panelServers.Visibility = index == 1 ? Visibility.Visible : Visibility.Collapsed;
        panelSettings.Visibility = index == 2 ? Visibility.Visible : Visibility.Collapsed;
        btnNavHome.Background = index == 0 ? XNavActive : XNavIdle;
        btnNavServers.Background = index == 1 ? XNavActive : XNavIdle;
        btnNavSettings.Background = index == 2 ? XNavActive : XNavIdle;
        if (index == 1)
        {
            SyncServersPanel();
        }
    }

    private bool IsConnected =>
        _config.SystemProxyItem.SysProxyType is ESysProxyType.ForcedChange or ESysProxyType.Pac
        || _config.TunModeItem.EnableTun;

    private ProfileItemModel? ActiveProfile =>
        ViewModel?.ProfilesViewModel.ProfileItems.FirstOrDefault(t => t.IndexId == _config.IndexId)
        ?? ViewModel?.ProfilesViewModel.ProfileItems.FirstOrDefault(t => t.IsActive);

    private async Task ToggleConnectionAsync()
    {
        if (ViewModel == null)
        {
            return;
        }
        if (IsConnected)
        {
            if (_config.TunModeItem.EnableTun)
            {
                ViewModel.StatusBarViewModel.EnableTun = false;
            }
            Exec(ViewModel.StatusBarViewModel.SystemProxyClearCmd);
        }
        else
        {
            if (_config.IndexId.IsNullOrEmpty() && ActiveProfile == null)
            {
                txtStatusSub.Text = "اول یک سرور انتخاب کن";
                ShowXPanel(1);
                return;
            }
            Exec(ViewModel.StatusBarViewModel.SystemProxySetCmd);
        }
        await Task.Delay(350);
        RefreshXHome();
    }

    private async Task BestServerAsync()
    {
        if (ViewModel == null || _xBestRunning)
        {
            return;
        }
        var items = ViewModel.ProfilesViewModel.ProfileItems;
        if (items.Count == 0)
        {
            txtBestState.Text = "سروری نیست؛ اول اشتراک یا کانفیگ اضافه کن";
            return;
        }
        _xBestRunning = true;
        btnBestServer.IsEnabled = false;
        txtBestState.Text = "در حال تست پینگ سرورها…";
        try
        {
            Exec(ViewModel.ProfilesViewModel.FastRealPingCmd);
            // FastRealPing updates Delay per server as results arrive; wait until
            // results settle (no change for 4s) or 45s max, then pick the fastest.
            var lastSignature = "";
            var stableSeconds = 0;
            for (var i = 0; i < 45; i++)
            {
                await Task.Delay(1000);
                var signature = string.Join(",", items.Select(t => t.Delay));
                if (signature == lastSignature && items.Any(t => t.Delay > 0))
                {
                    if (++stableSeconds >= 4)
                    {
                        break;
                    }
                }
                else
                {
                    stableSeconds = 0;
                    lastSignature = signature;
                }
            }
            var best = items.Where(t => t.Delay > 0).OrderBy(t => t.Delay).FirstOrDefault();
            if (best == null)
            {
                txtBestState.Text = "هیچ سروری پاسخ نداد";
                return;
            }
            await ViewModel.ProfilesViewModel.SetDefaultServer(best.IndexId);
            txtBestState.Text = $"بهترین: {best.Remarks} — {best.Delay} ms";
            if (!IsConnected)
            {
                Exec(ViewModel.StatusBarViewModel.SystemProxySetCmd);
            }
        }
        finally
        {
            _xBestRunning = false;
            btnBestServer.IsEnabled = true;
            RefreshXHome();
        }
    }

    private RoutingItem? SaverRouting =>
        ViewModel?.StatusBarViewModel.RoutingItems.FirstOrDefault(t => t.Remarks?.Contains("Iran Data Saver") == true);

    private RoutingItem? GlobalRouting =>
        ViewModel?.StatusBarViewModel.RoutingItems.FirstOrDefault(t => t.Remarks?.Contains("Global") == true);

    private void ToggleDataSaver()
    {
        if (ViewModel == null)
        {
            return;
        }
        var target = togDataSaver.IsChecked == true ? SaverRouting : GlobalRouting;
        if (target == null)
        {
            txtDataSaverState.Text = "پیش‌فرض مسیریابی پیدا نشد؛ از تنظیمات مسیریابی بررسی کن";
            return;
        }
        ViewModel.StatusBarViewModel.SelectedRouting = target;
    }

    private async Task ServerCardSelectedAsync()
    {
        if (_xSyncing || ViewModel == null || lstServers.SelectedItem is not ProfileItemModel item)
        {
            return;
        }
        ViewModel.ProfilesViewModel.SelectedProfile = item;
        ViewModel.ProfilesViewModel.SelectedProfiles = [item];
        if (item.IndexId != _config.IndexId)
        {
            await ViewModel.ProfilesViewModel.SetDefaultServer(item.IndexId);
            RefreshXHome();
        }
    }

    private void SyncServersPanel()
    {
        if (ViewModel == null)
        {
            return;
        }
        _xSyncing = true;
        try
        {
            if (!ReferenceEquals(lstServers.ItemsSource, ViewModel.ProfilesViewModel.ProfileItems))
            {
                lstServers.ItemsSource = ViewModel.ProfilesViewModel.ProfileItems;
            }
            if (!ReferenceEquals(cmbGroups.ItemsSource, ViewModel.ProfilesViewModel.SubItems))
            {
                cmbGroups.ItemsSource = ViewModel.ProfilesViewModel.SubItems;
            }
            cmbGroups.SelectedItem = ViewModel.ProfilesViewModel.SelectedSub;
            var active = ActiveProfile;
            if (active != null && !ReferenceEquals(lstServers.SelectedItem, active))
            {
                lstServers.SelectedItem = active;
            }
        }
        finally
        {
            _xSyncing = false;
        }
    }

    private void OnStatistics(ServerSpeedItem update)
    {
        // Only the active server's numbers belong on the home card.
        if (update.IndexId.IsNotEmpty() && update.IndexId != _config.IndexId)
        {
            return;
        }
        txtStatsDown.Text = Utils.HumanFy(update.TodayDown);
        txtStatsUp.Text = Utils.HumanFy(update.TodayUp);
        txtSpeedDown.Text = $"↓ {Utils.HumanFy(update.ProxyDown)}/s";
        txtSpeedUp.Text = $"↑ {Utils.HumanFy(update.ProxyUp)}/s";
    }

    private void RefreshXHome()
    {
        if (ViewModel == null)
        {
            return;
        }
        var connected = IsConnected;
        var active = ActiveProfile;
        var (code, faName) = CountryInfo.Parse(active?.Remarks);

        if (connected)
        {
            _xConnectedSince ??= DateTime.Now;
            txtStatusTitle.Text = faName.Length > 0 ? $"متصلی به {faName}" : "متصلی";
        }
        else
        {
            _xConnectedSince = null;
            txtStatusTitle.Text = "قطع است";
            txtDuration.Text = "—";
            txtSpeedDown.Text = "";
            txtSpeedUp.Text = "";
        }

        if (active != null)
        {
            var ping = active.Delay > 0 ? $"{active.Delay} ms" : "ping —";
            txtStatusSub.Text = $"{ping}  ·  {active.ConfigType}" + (code.Length > 0 ? $"  ·  {code}" : "");
            txtCurrentServer.Text = active.Remarks ?? "";
        }
        else
        {
            txtStatusSub.Text = "سروری انتخاب نشده";
            txtCurrentServer.Text = "";
        }

        txtConnectHint.Text = connected ? "برای قطع بزن" : "برای وصل شدن بزن";
        txtDiscV.Foreground = connected ? XAccentBrush : XDimBrush;
        discEllipse.Stroke = connected ? XAccentBrush : XDimBrush;
        discShadow.Opacity = connected ? 0.55 : 0.0;

        if (_xConnectedSince != null)
        {
            var span = DateTime.Now - _xConnectedSince.Value;
            txtDuration.Text = span.TotalHours >= 1
                ? $"{(int)span.TotalHours}:{span.Minutes:00}:{span.Seconds:00}"
                : $"{span.Minutes:00}:{span.Seconds:00}";
        }

        // Data-saver toggle reflects the real active routing.
        var saver = SaverRouting;
        var selected = ViewModel.StatusBarViewModel.SelectedRouting;
        var saverOn = saver != null && selected != null && selected.Id == saver.Id;
        _xSyncing = true;
        try
        {
            togDataSaver.IsChecked = saverOn;
            txtDataSaverState.Text = saver == null
                ? ""
                : saverOn ? "فعال است" : $"خاموش است — مسیریابی فعلی: {selected?.Remarks}";
            togTunSettings.IsChecked = ViewModel.StatusBarViewModel.EnableTun;
            if (!ReferenceEquals(cmbRoutingSettings.ItemsSource, ViewModel.StatusBarViewModel.RoutingItems))
            {
                cmbRoutingSettings.ItemsSource = ViewModel.StatusBarViewModel.RoutingItems;
            }
            if (selected != null && !ReferenceEquals(cmbRoutingSettings.SelectedItem, selected))
            {
                cmbRoutingSettings.SelectedItem = selected;
            }
        }
        finally
        {
            _xSyncing = false;
        }

        var proxyType = _config.SystemProxyItem.SysProxyType;
        btnProxySet.Background = proxyType == ESysProxyType.ForcedChange ? XNavActive : XNavIdle;
        btnProxyClear.Background = proxyType == ESysProxyType.ForcedClear ? XNavActive : XNavIdle;
        btnProxyPac.Background = proxyType == ESysProxyType.Pac ? XNavActive : XNavIdle;
        btnProxyNothing.Background = proxyType == ESysProxyType.Unchanged ? XNavActive : XNavIdle;

        if (panelServers.Visibility == Visibility.Visible)
        {
            SyncServersPanel();
        }
    }
}
