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
    private string _xTraffic = "";

    private void RefreshTrafficLine()
    {
        var dur = _xConnectedSince == null ? "" : $"   ·   {(DateTime.Now - _xConnectedSince.Value):hh\\:mm\\:ss}";
        txtTrafficLine.Text = _xTraffic.Length > 0 ? _xTraffic + dur : (dur.Length > 0 ? dur.Trim(' ', '·') : "");
    }

    private static readonly Brush XAccentBrush = new SolidColorBrush(Color.FromRgb(0x17, 0x14, 0x10));
    private static readonly Brush XDimBrush = new SolidColorBrush(Color.FromRgb(0x8B, 0x84, 0x74));
    private static readonly Brush XNavActive = new SolidColorBrush(Color.FromRgb(0xE8, 0xDC, 0xC3));
    private static readonly Brush XNavIdle = Brushes.Transparent;
    private static readonly Brush XDarkBrush = new SolidColorBrush(Color.FromRgb(0x17, 0x14, 0x10));
    private static readonly Brush XTextBrush = new SolidColorBrush(Color.FromRgb(0xF3, 0xEF, 0xE8));

    private void InitXShell()
    {
        btnNavHome.Click += (_, _) => ShowXPanel(0);
        btnNavServers.Click += (_, _) => ShowXPanel(1);
        btnNavSettings.Click += (_, _) => ShowXPanel(2);
        ShowXPanel(0);

        btnConnect.Click += async (_, _) => await ToggleConnectionAsync();
        btnBestServer.Click += async (_, _) => await BestServerAsync();
        togDataSaver.Click += (_, _) => ToggleDataSaver();
        btnDataSaverPill.Click += (_, _) => { togDataSaver.IsChecked = togDataSaver.IsChecked != true; ToggleDataSaver(); RefreshXHome(); };

        // Servers
        lstServers.SelectionChanged += async (_, _) => await ServerCardSelectedAsync(lstServers);
        lstHomeServers.SelectionChanged += async (_, _) => await ServerCardSelectedAsync(lstHomeServers);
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
        btnAddScan.Click += (_, _) => Exec(ViewModel?.AddServerViaScanCmd);
        btnAddImage.Click += (_, _) => Exec(ViewModel?.AddServerViaImageCmd);
        btnSubUpdateAll.Click += (_, _) => Exec(ViewModel?.SubUpdateCmd);
        btnAddVless.Click += (_, _) => Exec(ViewModel?.AddVlessServerCmd);
        btnAddVmess.Click += (_, _) => Exec(ViewModel?.AddVmessServerCmd);
        btnAddSs.Click += (_, _) => Exec(ViewModel?.AddShadowsocksServerCmd);
        btnAddTrojan.Click += (_, _) => Exec(ViewModel?.AddTrojanServerCmd);
        btnAddHy2.Click += (_, _) => Exec(ViewModel?.AddHysteria2ServerCmd);
        btnAddWg.Click += (_, _) => Exec(ViewModel?.AddWireguardServerCmd);
        btnAddSocks.Click += (_, _) => Exec(ViewModel?.AddSocksServerCmd);
        btnAddHttp.Click += (_, _) => Exec(ViewModel?.AddHttpServerCmd);
        btnAddTuic.Click += (_, _) => Exec(ViewModel?.AddTuicServerCmd);
        btnAddAnytls.Click += (_, _) => Exec(ViewModel?.AddAnytlsServerCmd);
        btnAddNaive.Click += (_, _) => Exec(ViewModel?.AddNaiveServerCmd);
        btnAddMasque.Click += (_, _) => Exec(ViewModel?.AddMasqueServerCmd);
        btnAddCustom.Click += (_, _) => Exec(ViewModel?.AddCustomServerCmd);
        btnAddPolicy.Click += (_, _) => Exec(ViewModel?.AddPolicyGroupServerCmd);
        btnAddChain.Click += (_, _) => Exec(ViewModel?.AddProxyChainServerCmd);
        btnAddOutbound.Click += (_, _) => Exec(ViewModel?.AddCustomOutboundServerCmd);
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
        btnUwp.Click += (_, _) => MenuSettingsSetUWP_Click(btnUwp, new RoutedEventArgs());
        btnMinimizeTray.Click += (_, _) => MenuClose_Click(btnMinimizeTray, new RoutedEventArgs());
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
        btnNavHome.Foreground = index == 0 ? XDarkBrush : XTextBrush;
        btnNavServers.Foreground = index == 1 ? XDarkBrush : XTextBrush;
        btnNavSettings.Foreground = index == 2 ? XDarkBrush : XTextBrush;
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
                txtStatusSub.Text = "Select a server first";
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
            txtBestState.Text = "No servers yet — add a subscription or config first.";
            return;
        }
        _xBestRunning = true;
        btnBestServer.IsEnabled = false;
        txtBestState.Text = "Testing server ping…";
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
                txtBestState.Text = "No server responded.";
                return;
            }
            await ViewModel.ProfilesViewModel.SetDefaultServer(best.IndexId);
            txtBestState.Text = $"Best: {best.Remarks} — {best.Delay} ms";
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
            txtDataSaverState.Text = "Data-saver routing preset not found; check Routing rules.";
            return;
        }
        ViewModel.StatusBarViewModel.SelectedRouting = target;
    }

    private async Task ServerCardSelectedAsync(ListBox source)
    {
        if (_xSyncing || ViewModel == null || source.SelectedItem is not ProfileItemModel item)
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
            if (!ReferenceEquals(lstHomeServers.ItemsSource, ViewModel.ProfilesViewModel.ProfileItems))
            {
                lstHomeServers.ItemsSource = ViewModel.ProfilesViewModel.ProfileItems;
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
            if (active != null && !ReferenceEquals(lstHomeServers.SelectedItem, active))
            {
                lstHomeServers.SelectedItem = active;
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
        _xTraffic = $"↓ {Utils.HumanFy(update.TodayDown)}   ↑ {Utils.HumanFy(update.TodayUp)}   ·   ↓ {Utils.HumanFy(update.ProxyDown)}/s  ↑ {Utils.HumanFy(update.ProxyUp)}/s";
        RefreshTrafficLine();
    }

    private void RefreshXHome()
    {
        if (ViewModel == null)
        {
            return;
        }
        var connected = IsConnected;
        var active = ActiveProfile;
        var (code, countryName) = CountryInfo.Parse(active?.Remarks);

        if (connected)
        {
            _xConnectedSince ??= DateTime.Now;
            txtStatusTitle.Text = countryName.Length > 0 ? $"Connected to {countryName}" : "Connected";
        }
        else
        {
            _xConnectedSince = null;
            txtStatusTitle.Text = "Disconnected";
            _xTraffic = "";
        }

        if (active != null)
        {
            var ping = active.Delay > 0 ? $"{active.Delay} ms" : "ping —";
            txtStatusSub.Text = $"{ping}  ·  {active.ConfigType}" + (code.Length > 0 ? $"  ·  {code}" : "");
            txtCurrentServer.Text = active.Remarks ?? "";
        }
        else
        {
            txtStatusSub.Text = "No server selected";
            txtCurrentServer.Text = "";
        }

        txtConnectHint.Text = connected ? "Tap to disconnect" : "Tap to connect";
        powerArc.Stroke = connected ? XAccentBrush : XDimBrush;
        powerStem.Stroke = connected ? XAccentBrush : XDimBrush;
        fillStop1.Color = connected ? Color.FromRgb(0xF1, 0xE7, 0xD0) : Color.FromRgb(0x05, 0x05, 0x05);
        fillStop2.Color = connected ? Color.FromRgb(0xD9, 0xC6, 0x9A) : Color.FromRgb(0x05, 0x05, 0x05);
        txtConnectHint.Foreground = connected ? XDarkBrush : XDimBrush;

RefreshTrafficLine();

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
                : saverOn ? "On" : $"Off — current routing: {selected?.Remarks}";
            btnDataSaverPill.Content = saverOn ? "Data Saver: On" : "Data Saver: Off";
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

        txtHomeEmpty.Visibility = ViewModel.ProfilesViewModel.ProfileItems.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        var inbound = ViewModel.StatusBarViewModel.InboundDisplay;
        txtInboundInfo.Text = string.IsNullOrWhiteSpace(inbound) ? "" : $"Local proxy: {inbound}";
        SyncServersPanel();
    }
}
