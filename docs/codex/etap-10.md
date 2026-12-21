# Етап 10: аркебуза і вкладка торгівлі

Загальні правила в `docs/codex/README.md`. Обидва завдання в моді `neoforge/towny-recruits`, тому зроби
їх в одній гілці `codex/10-arquebus-embargo` і одним PR, з однією новою версією
`townyrecruits-1.5.2-empirecraft.13`. Це клієнтсько-серверний мод: у README мода і в PR нагадай,
що гравцям теж треба поставити новий jar.

## 10.1 Рекрути стріляють з вогнепальної зброї Siegeworks

Власник підтвердив 21.12.2026.

Зараз рекрут уміє стріляти з мушкета Thirty Years War (`TywGuns.java`, `TywGunGoal.java`,
реєстрація в `TownyRecruits.java`, `Guns.tyw()`). Зроби так само для зброї Siegeworks:

- Предмети: `siegeworks:arquebus` і `siegeworks:hand_cannon` (обидва це `me.mss1r.siegeworks.item.FirearmItem`).
- Заряджання і постріл у моді йдуть через `me.mss1r.siegeworks.gameplay.firearm`:
  `FirearmStack`, `FirearmLoad` (з `Charge`, `Operation`, `FireRequirement`) і `FirearmActions`.
  Подивись через `javap -p -c`, як гравець заряджає і стріляє, і повтори це для рекрута.
- Набій: `siegeworks:black_powder` і куля або дріб, які приймає зброя (`round_shot`, `grapeshot`;
  перевір у `FirearmLoad`, що саме). Беруться з рюкзака рекрута, як патрони TYW.
- Гніт (matchlock) у рекрута вважається запаленим, окремий предмет для гніту не потрібен.
- Немає набоїв: рекрут не стріляє і, як з мушкетом TYW, б'ється врукопаш або відходить.
- Класи Siegeworks кличе лише один новий клас (наприклад `SiegeGuns.java`), і тільки якщо
  `ModList.get().isLoaded("siegeworks")`. Без Siegeworks мод має завантажуватись.
- Не міняй поведінку мушкета TYW і цибулі/арбалета.
- Додай у `validation/verify_neoforge_pack.py` перевірку за зразком `check_optional_tyw`:
  класи Siegeworks, які ти кличеш, справді є в jar Siegeworks із `server/mods`.
- Додай крок в `neoforge/tests/ingame/.../InGameTest.java` за зразком кроку `weapons()`
  (кам'яна смуга, стрілець і ціль на одному рівні, перевірка, що набоїв поменшало і ціль поранена).
  Сам ігровий тест не запускай, його запустить Claude.

## 10.2 Прибрати вкладку «Ембарго»

Власник просив прибрати неактивну вкладку, пов'язану з торгівлею. Скріншоту немає. Найімовірніше
це кнопка «Ембарго» (`BUTTON_EMBARGOES` / `embargoButton`, відкриває
`com.talhanation.recruits.client.gui.diplomacy.EmbargoScreen`) у головному екрані посланця
`com.talhanation.recruits.client.gui.MessengerMainScreen` з мода `recruits-1.21.1-1.15.2-empirecraft.1.jar`.
Ембарго забороняє торгівлю з фракцією Villager Recruits, а в нас фракції замінено містами й націями.

- Сховай лише цю кнопку клієнтським міксином у `towny-recruits` (як `TacticalScreenMixin`, список `"client"`
  у `townyrecruits.mixins.json`). Решту вкладок посланця («Повідомлення», «Договори») не чіпай.
- Сервер, мережу й дані ембарго не видаляй.
- У PR у розділі «Відкриті питання» прямо напиши, що це припущення, і попроси власника підтвердити
  в грі, що зникла саме та вкладка. Якщо ти знайдеш іншу кнопку торгівлі, яка в нашому паку точно нічого не робить,
  не видаляй її, а опиши в PR, де вона.
