# Рекрути зі зброєю Thirty Years War і облогові машини Siegeworks

Запит власника: рекрути мають користуватись зброєю з Epic Knights: Thirty Years War і облоговими
машинами Siegeworks. Механіку облоги власник лишив на розсуд розробника.

## Що вже працювало

- **Холодна зброя.** Піки, алебарди, протазани, рапіри, полекси TYW і Epic Knights це
  `MedievalWeaponItem extends SwordItem`. Villager Recruits бере в бій будь-який меч, тож їх
  достатньо дати рекруту в руку. Нового коду не треба.
- **Облогові машини.** У Siegeworks є власна інтеграція з Villager Recruits
  (`me.mss1r.siegeworks.integration.recruits`), вона вмикається, коли мод `recruits` завантажено.
  Екіпаж машини це облоговий інженер `recruits:siege_engineer`. Гравець наказує через екран команд
  рекрутів, вкладка облоги: посадити екіпаж, цілитись, стріляти, зійти. Підтримано всі машини:
  кульверина, серпантина, таран, онагр, требушет, баштовий арбалет, аркбаліста, мантелет, Монс Мег,
  облогова вежа, драбина, хвача.

## Що не працювало і що зроблено

Рушниці TYW (`baroque_matchlock_musket`, `baroque_wheellock_pistol`) успадковують `CrossbowItem`.
Рекрут-арбалетник брав мушкет за арбалет і намагався стріляти болтами, а наш `townyrecruits`
уже вимикав арбалетний режим для рушниць. Тому рекрут з мушкетом просто стояв.

`townyrecruits-1.5.2-empirecraft.10`:

- `TywGuns` єдиний клас, що знає про TYW (`GunItem`, `getReloadTicks`, `performShooting`).
  Його кличуть лише коли мод `thirtyyearswar` завантажено (`Guns.tyw()`).
- `TywGunGoal` (ціль з пріоритетом 0, тільки для найнятих рекрутів з увімкненим дальнім боєм):
  1. чекає перезаряджання за налаштуваннями мода (мушкет 52 тіки);
  2. бере ціль, якщо `shouldAttack` дозволяє (війна між націями, тактичний шар), до 48 блоків;
  3. наводиться з упередженням `TacticalAim.predict`, не стріляє крізь своїх (`TacticalAim.clear`),
     слухається залпів і наказу «стій» (`TacticalFire`);
  4. списує один паперовий патрон з рюкзака (комірки з індексом від 6, як стріли) і стріляє рідним пострілом
     мода, тому шкода, розкид і пробиття броні ті самі, що в гравця.
- `Guns.gun` тепер правдиве і для рушниць TYW, `Guns.ammo` дає `thirtyyearswar:paper_cartridge`.
  Через це поповнення з полкової скрині (`Supplies`) і тактичний поділ на стрільців працюють без змін.
- `validation/verify_neoforge_pack.py` (`check_optional_tyw`): будь-який клас `townyrecruits`, крім
  `TywGuns`, з посиланням на `com/magistuarmory/thirtyyearswar/` це помилка перевірки. Так ми не
  повторимо падіння сервера, як було з `musketmod`.

## Знайдена помилка в Siegeworks (не виправлено)

`siegeworks-neoforge-0.1.0-beta.11`, клієнт: `SiegeClientPlatformImpl$RecruitsBridge.returnToMount`
кличе `com.talhanation.recruits.network.RecruitsNetwork.sendToServer` і
`MessageBackToMountEntity`. У нашому форку Villager Recruits (`recruits-1.21.1-1.15.2-empirecraft.1`)
цих класів немає, мережа там через `Main.SIMPLE_CHANNEL`. Наслідок: кнопка повернення рекрута на
машину дасть `NoClassDefFoundError` у клієнта. Решту 115 звертань Siegeworks до рекрутів перевірено
статично, вони існують. Виправити можна або в форку рекрутів (додати сумісний `RecruitsNetwork`),
або в Siegeworks; сорців форка рекрутів у репозиторії немає, тому лишено як питання.

## Перевірки

`run_server_itest.py`, крок `weapons`:

- арбалетника наймає мер, у руку мушкет, у рюкзак 3 патрони; банда наймає рекрута; нації у війні;
- через 160 тіків патронів менше трьох і рекрут банди поранений чи вбитий;
- рушниця TYW визнана `Guns.gun`, набій `paper_cartridge`; піка TYW це меч і лишається в руці;
- Siegeworks визнає `recruits:siege_engineer` екіпажем (`SiegeOperatorRegistry.isRegisteredOperator`),
  кульверина ставиться поруч.

Не перевірено: живий клієнт, екран команд облоги, стрільба машин з екіпажем рекрутів, пістоль
(той самий клас `GunItem`, окремо не стріляли).

## Відкат

Повернути `townyrecruits-1.5.2-empirecraft.9.jar` з історії git у `server/mods`, прибрати .10.
Дані світу не змінюються.
