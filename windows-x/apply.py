import pathlib, shutil, sys
root = pathlib.Path(sys.argv[1])
def patch(rel, old, new):
    p = root / rel
    s = p.read_text(encoding='utf-8-sig')
    assert old in s, rel
    p.write_text(s.replace(old, new, 1), encoding='utf-8', newline='')
patch('v2rayN/ServiceLib/Handler/ConfigHandler.cs',
"""        config.UiItem ??= new();
        config.UiItem.MainColumnItem ??= [];""",
"""        config.UiItem ??= new();
        // v2rayNG X defaults: dark theme, emerald accent
        config.UiItem.CurrentTheme ??= nameof(ETheme.Dark);
        config.UiItem.ColorPrimaryName ??= "green";
        config.UiItem.MainColumnItem ??= [];""")
patch('v2rayN/ServiceLib/Handler/ConfigHandler.cs',
"""        var maxSort = items.Count;
        //Bypass the mainland""",
'''        var maxSort = items.Count;
        // v2rayNG X: Iran data-saver (Iran direct, ads blocked, rest proxy)
        var itemSaver = new RoutingItem()
        {
            Remarks = "Iran Data Saver",
            Url = string.Empty,
            Sort = maxSort + 1,
        };
        await AddBatchRoutingRules(itemSaver, """
        [
          {"remarks":"Block ads","outboundTag":"block","domain":["geosite:category-ads-all"]},
          {"remarks":"Iran domains direct","outboundTag":"direct","domain":["geosite:category-ir"]},
          {"remarks":"Iran IPs direct","outboundTag":"direct","ip":["geoip:ir"]},
          {"remarks":"Private direct","outboundTag":"direct","ip":["geoip:private"],"domain":["geosite:private"]}
        ]
        """);
        //Bypass the mainland''')
patch('v2rayN/ServiceLib/Handler/ConfigHandler.cs',
"            Sort = maxSort + 1,\n        };\n        await AddBatchRoutingRules(item2,",
"            Sort = maxSort + 2,\n        };\n        await AddBatchRoutingRules(item2,")
patch('v2rayN/ServiceLib/Handler/ConfigHandler.cs',
"            Sort = maxSort + 2,\n        };\n        await AddBatchRoutingRules(item3,",
"            Sort = maxSort + 3,\n        };\n        await AddBatchRoutingRules(item3,")
patch('v2rayN/ServiceLib/Handler/ConfigHandler.cs',
"            Sort = maxSort + 3,\n        };\n        await AddBatchRoutingRules(item1,",
"            Sort = maxSort + 4,\n        };\n        await AddBatchRoutingRules(item1,")
patch('v2rayN/ServiceLib/Handler/ConfigHandler.cs',
"        if (!blImportAdvancedRules)\n        {\n            await SetDefaultRouting(config, item2);\n        }",
"        if (!blImportAdvancedRules)\n        {\n            await SetDefaultRouting(config, itemSaver);\n        }")
patch('v2rayN/v2rayN/Views/MainWindow.xaml','Title="v2rayN"','Title="v2rayNG X"')
icons = pathlib.Path(__file__).parent / 'icons'
for ico in icons.glob('*.ico'):
    shutil.copy(ico, root / 'v2rayN/v2rayN/Resources' / ico.name)
print('X patch applied')
