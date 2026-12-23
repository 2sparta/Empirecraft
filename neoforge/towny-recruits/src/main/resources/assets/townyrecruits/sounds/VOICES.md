# Голоси рекрутів Empirecraft

Записи створено локальним синтезом української мови через Piper 1.9.2 та модель `uk_UA-ukrainian_tts-medium`. Обидва чоловічі тембри змодельовані з різних сумішей голосових векторів цієї моделі з корекцією висоти тону. Для вигуків і стогонів синтезовано окремі голосні та приголосні й відредаговано тривалість, висоту й затухання. Аудіозаписів людей або звуків з інших ігор у файлах немає.

Для кожного файла джерело синтезу однакове. У сховищі моделей указано MIT, у картці цієї моделі для навчального набору вказано CC0. Створені для мода записи поширюються за CC0 1.0. [Piper](https://github.com/OHF-Voice/piper1-gpl) · [Сховище моделей MIT](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/README.md) · [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/uk/uk_UA/ukrainian_tts/medium/MODEL_CARD) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)

FFmpeg використано для обрізання пауз, вирівнювання гучності, обмеження піків і кодування в моно Ogg Vorbis 44 100 Гц.

| Файл у `voice/` | Тембр | Синтезований матеріал |
| --- | --- | --- |
| `hurt_1.ogg` | А | Різкий відкритий вигук болю |
| `hurt_2.ogg` | Б | Короткий горловий стогін |
| `hurt_3.ogg` | А | Уривчастий видих із голосом |
| `hurt_4.ogg` | Б | Низький здавлений вигук |
| `death_1.ogg` | А | Протяжний низхідний стогін |
| `death_2.ogg` | Б | Затихаючий відкритий стогін |
| `death_3.ogg` | А | Приглушений стогін із видихом |
| `hire_1.ogg` | А | «Служу державі!» |
| `hire_2.ogg` | Б | «Мій меч ваш!» |
| `hire_3.ogg` | А | «До ваших послуг!» |
| `order_1.ogg` | А | «Слухаюсь!» |
| `order_2.ogg` | А | «Буде зроблено!» |
| `order_3.ogg` | Б | «Так, пане!» |
| `order_4.ogg` | А | «Виконую!» |
| `order_5.ogg` | Б | «Рушаємо!» |
| `attack_1.ogg` | А | «До бою!» |
| `attack_2.ogg` | Б | «За державу!» |
| `attack_3.ogg` | А | «Бий ворога!» |
| `attack_4.ogg` | Б | «Вперед!» |
| `downed_1.ogg` | А | «Допоможіть...» |
| `downed_2.ogg` | Б | «Я поранений...» |
| `revived_1.ogg` | А | «Дякую, брате!» |
| `revived_2.ogg` | Б | «Я ще постою!» |

## Етап 11.1

Синтезовано 87 спільних реплік і дев’ять наборів по 13 реплік. Для спільного набору використано три змодельовані тембри А, Б і В. Культурні ролі мають окремі налаштування висоти й темпу. Piper 1.9.2 створив мовлення, FFmpeg вирівняв його до цільових −19 LUFS і закодував у моно Ogg Vorbis 44 100 Гц.

Кожна культура має два окремі мовні кличі. Для Русі використано українську вимову й стилізовані руські формули. Суахілі для набору Малі є ігровою стилізацією. Для нього використано фонетичний запис у змодельованому українському тембрі через умови поширення вихідного корпусу Lanfrica. [Опис корпусу Lanfrica](https://lanfrica.com/en/record/kiswahili-tts-dataset)

Під час добору українських реплік зіставляв озвучку з автоматичним розпізнаванням. Частину українських реплік отримано з української моделі зі зміною тембру й темпу після нерозбірливих дублів у чужомовних моделях. Спосіб позначено в таблицях. Вимову й акценти носії мов ще не підтвердили.

### Джерела і ліцензії

Моделі взято зі сховища Piper Voices. Ліцензія в таблиці стосується згенерованого файла. Для файлів із моделями, в основі яких є корпус CC BY, збережено атрибуцію й указано CC BY 4.0. [Piper](https://github.com/OHF-Voice/piper1-gpl) · [Piper Voices](https://huggingface.co/rhasspy/piper-voices) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

- `uk_UA-ukrainian_tts-medium`. Український корпус CC0, наведений у картці моделі. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/uk/uk_UA/ukrainian_tts/medium/MODEL_CARD)
- `fr_FR-gilles-low`. Французький одноголосий корпус CC0, наведений у картці моделі. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/fr/fr_FR/gilles/low/MODEL_CARD)
- `no_NO-nvcc-medium`. Норвезький корпус CC0 від Språkbanken. У тембрі змішано два голосові вектори. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/no/no_NO/nvcc/medium/MODEL_CARD)
- `kk_KZ-iseke-x_low`. KazakhTTS, ISSAI Nazarbayev University, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/kk/kk_KZ/iseke/x_low/MODEL_CARD)
- `ar_JO-clartts-medium`. ClArTTS, корпус класичної арабської від ClArTTS, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/ar/ar_JO/clartts/medium/MODEL_CARD)
- `zh_CN-chaowen-medium`. Китайський корпус OHF Voice Datasets CC0. Базову модель навчено на Hi-Fi TTS, читач 92, Cori Samuel, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/zh/zh_CN/chaowen/medium/MODEL_CARD) · [Hi-Fi TTS](https://www.openslr.org/109/)
- `ja_JP-kokoro-medium`. Kokoro Speech Dataset з читань LibriVox у суспільному надбанні. Картка вказує CC0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/ja/ja_JP/kokoro/medium/MODEL_CARD)
- `el_GR-rapunzelina-medium`. Грецький одноголосий корпус CC0. Базову модель навчено на Hi-Fi TTS, читач 92, Cori Samuel, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/main/el/el_GR/rapunzelina/medium/MODEL_CARD) · [Hi-Fi TTS](https://www.openslr.org/109/)

### Спільні репліки

| Файл у `voice/` | Текст або опис | Тембр | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- |
| `hurt_5.ogg` | Зачепили! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_6.ogg` | Подряпина! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_7.ogg` | Боляче ж! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_8.ogg` | Тримаюсь! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_9.ogg` | Пробили! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_10.ogg` | Кров іде! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_11.ogg` | По руці! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_12.ogg` | Ще стою! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_13.ogg` | Короткий стогін болю | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hurt_14.ogg` | Шипіння крізь зуби | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `death_4.ogg` | Прощавайте, браття... | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `death_5.ogg` | Мамо... | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `death_6.ogg` | Не судилось... | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `death_7.ogg` | Мій час настав... | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `death_8.ogg` | Затихаючий хрип | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hire_4.ogg` | За добре золото служитиму! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hire_5.ogg` | Веди, пане! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hire_6.ogg` | Можете на мене зважити! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hire_7.ogg` | Піду під ваш стяг! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hire_8.ogg` | Присягаю на вірність! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_6.ogg` | Чуємо! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_7.ogg` | Вже йдемо! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_8.ogg` | Як звелиш! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_9.ogg` | Воля ваша! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_10.ogg` | Зрозумів, пане! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_11.ogg` | Ми готові! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `order_12.ogg` | Почув наказ! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_5.ogg` | Двічі не вмирати! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_6.ogg` | Ура! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_7.ogg` | Бий їх! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_8.ogg` | Не відступати! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_9.ogg` | За нашу землю! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_10.ogg` | Змикай лави! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_11.ogg` | Ворог попереду! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_12.ogg` | Мечі наголо! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_13.ogg` | Не дайте пройти! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_14.ogg` | За стягом! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_15.ogg` | Стрічай їх! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `attack_16.ogg` | Браття, до зброї! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `downed_3.ogg` | Не кидайте мене! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `downed_4.ogg` | Підведіть мене... | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `downed_5.ogg` | Не чую ніг... | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `downed_6.ogg` | Брате, подай руку... | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `revived_3.ogg` | Ще повоюємо! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `revived_4.ogg` | Виручив ти мене! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `revived_5.ogg` | Я вже на ногах! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `revived_6.ogg` | Життя тобі завдячую! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_1.ogg` | Один готовий! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_2.ogg` | Лягай! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_3.ogg` | Отак тобі! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_4.ogg` | Впав ворог! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_5.ogg` | З цим покінчено! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_6.ogg` | Скінчилась твоя хода! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_7.ogg` | Ще одного здолав! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `kill_8.ogg` | Лишайся під землею! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `charge_1.ogg` | Ура-а-а! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `charge_2.ogg` | Впере-е-ед! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `charge_3.ogg` | Слава-а-а! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `charge_4.ogg` | Биймо-о-о! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `charge_5.ogg` | За на-а-аших! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `charge_6.ogg` | До бо-о-ою! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `follow_1.ogg` | За тобою, пане! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `follow_2.ogg` | Не відстаємо! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `follow_3.ogg` | Тримаймося разом! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `follow_4.ogg` | Йду за вами! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `follow_5.ogg` | Тримаймо слід! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hold_1.ogg` | Стоїмо! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hold_2.ogg` | Ні кроку назад! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hold_3.ogg` | Тримай рубіж! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hold_4.ogg` | З місця ані руш! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `hold_5.ogg` | Лаву не ламати! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `fire_1.ogg` | Вогонь! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `fire_2.ogg` | Цілься! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `fire_3.ogg` | Пали! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `fire_4.ogg` | Дай залп! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `fire_5.ogg` | Разом, стріляй! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `fire_6.ogg` | Не барися, бий! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_1.ogg` | Курва! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_2.ogg` | Бляха! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_3.ogg` | Сучий сину! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_4.ogg` | Трясця твоїй матері! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_5.ogg` | Дідько! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_6.ogg` | Холера ясна! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_7.ogg` | Чорт би тебе вхопив! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_8.ogg` | А щоб тебе грім побив! | В | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_9.ogg` | Хай тобі грець! | А | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `curse_10.ogg` | Пся крев! | Б | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Русь (`rus`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `rus/attack_1.ogg` | За Русь! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/attack_2.ogg` | За князя! (Руський клич у сучасній українській вимові) | За князя! | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/attack_3.ogg` | За землю Руську! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/attack_4.ogg` | Стій за свій град! (Українська) | Збігається з реплікою українською | Руський дружинник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/charge_1.ogg` | За Руськую землю! (Стилізація руської формули) | За руську землю! | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/charge_2.ogg` | Разом, браття! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/order_1.ogg` | Чую, княже! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/order_2.ogg` | Буде воля твоя! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/order_3.ogg` | Щити вгору! (Українська) | Збігається з реплікою українською | Руський дружинник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/hurt_1.ogg` | Кров пішла! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/hurt_2.ogg` | Та встою! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/kill_1.ogg` | Ворог упав! (Українська) | Збігається з реплікою українською | Руський дружинник, озвучення | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `rus/kill_2.ogg` | Ще стою на землі! (Українська) | Збігається з реплікою українською | Руський дружинник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Захід (`western`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `western/attack_1.ogg` | За корону! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/attack_2.ogg` | Montjoie ! (Французька) | Монжуа, бойовий клич! | Франкомовний лицар, озвучення | `fr_FR-gilles-low` | CC0 1.0 |
| `western/attack_3.ogg` | Вірні присязі! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/attack_4.ogg` | За нашого короля! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/charge_1.ogg` | En avant ! (Французька) | Уперед! | Франкомовний лицар, озвучення | `fr_FR-gilles-low` | CC0 1.0 |
| `western/charge_2.ogg` | Удармо разом! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/order_1.ogg` | Слухаю, пане! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/order_2.ogg` | Готові! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/order_3.ogg` | До строю! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/hurt_1.ogg` | Пробив обладунок! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/hurt_2.ogg` | Подряпина! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/kill_1.ogg` | Він упав! (Українська) | Збігається з реплікою українською | Франкомовний лицар, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `western/kill_2.ogg` | Наше поле! (Українська) | Збігається з реплікою українською | Франкомовний лицар, українські фонеми в іншомовній моделі | `fr_FR-gilles-low` | CC0 1.0 |

### Північ (`northern`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `northern/attack_1.ogg` | За ярла! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/attack_2.ogg` | Skjoldmur! (Норвезька) | Стіна щитів! | Норвезький вояк, озвучення | `no_NO-nvcc-medium` | CC0 1.0 |
| `northern/attack_3.ogg` | За північ! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/attack_4.ogg` | Щити стулити! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/charge_1.ogg` | Til Valhall! (Норвезька) | До Вальгалли! | Норвезький вояк, озвучення | `no_NO-nvcc-medium` | CC0 1.0 |
| `northern/charge_2.ogg` | За ярлом! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/order_1.ogg` | Я чую! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/order_2.ogg` | Стрій готовий! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/order_3.ogg` | Стаємо щільно! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/hurt_1.ogg` | Вдарили! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/hurt_2.ogg` | Я не впав! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/kill_1.ogg` | Одного здолано! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `northern/kill_2.ogg` | Щит цілий! (Українська) | Збігається з реплікою українською | Норвезький вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Степ (`steppe`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `steppe/attack_1.ogg` | За кагана! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/attack_2.ogg` | Алға! (Казахська) | Уперед! | Казахськомовний вершник, озвучення | `kk_KZ-iseke-x_low` | CC BY 4.0 |
| `steppe/attack_3.ogg` | Степ із нами! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/attack_4.ogg` | Стріли вгору! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/charge_1.ogg` | Аттан! (Казахська) | Рушай у похід! | Казахськомовний вершник, озвучення | `kk_KZ-iseke-x_low` | CC BY 4.0 |
| `steppe/charge_2.ogg` | Рушай за вітром! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/order_1.ogg` | Чую наказ! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/order_2.ogg` | За тобою! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, українські фонеми в іншомовній моделі | `kk_KZ-iseke-x_low` | CC BY 4.0 |
| `steppe/order_3.ogg` | Ми рушили! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/hurt_1.ogg` | Зачепило мене! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/hurt_2.ogg` | Терплю! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/kill_1.ogg` | Збив вершника! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `steppe/kill_2.ogg` | Ворог у пилу! (Українська) | Збігається з реплікою українською | Казахськомовний вершник, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Схід (`eastern`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `eastern/attack_1.ogg` | За султана! (Українська) | Збігається з реплікою українською | Арабомовний вояк, українські фонеми в іншомовній моделі | `ar_JO-clartts-medium` | CC BY 4.0 |
| `eastern/attack_2.ogg` | يَلَّا! (Арабська) | Ну ж бо, уперед! | Арабомовний вояк, озвучення | `ar_JO-clartts-medium` | CC BY 4.0 |
| `eastern/attack_3.ogg` | Шаблі наголо! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/attack_4.ogg` | Не ламай стрій! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/charge_1.ogg` | إِلَى الأَمَامِ! (Арабська) | Уперед! | Арабомовний вояк, озвучення | `ar_JO-clartts-medium` | CC BY 4.0 |
| `eastern/charge_2.ogg` | Веди нас! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/order_1.ogg` | Чую, пане! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/order_2.ogg` | Вже рушаю! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/order_3.ogg` | Стрій зімкнуто! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/hurt_1.ogg` | Боляче! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/hurt_2.ogg` | Зачепило руку! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/kill_1.ogg` | Він лежить! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `eastern/kill_2.ogg` | Перемога за нами! (Українська) | Збігається з реплікою українською | Арабомовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Малі й савана (`african`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `african/attack_1.ogg` | За мансу! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/attack_2.ogg` | Kwa mfalme! (Суахілі) | За володаря! | Вояк савани, український синтез, змінені тембр і темп, фонетичний запис суахілі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/attack_3.ogg` | Савана з нами! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/attack_4.ogg` | За наш дім! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/charge_1.ogg` | Mbele! (Суахілі) | Уперед! | Вояк савани, український синтез, змінені тембр і темп, фонетичний запис суахілі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/charge_2.ogg` | Не спиняйся! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/order_1.ogg` | Я чую! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/order_2.ogg` | Готовий, пане! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/order_3.ogg` | Ідемо разом! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/hurt_1.ogg` | Зачепив бік! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/hurt_2.ogg` | Я встою! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/kill_1.ogg` | Упав один! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `african/kill_2.ogg` | Шлях вільний! (Українська) | Збігається з реплікою українською | Вояк савани, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Китай (`chinese`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `chinese/attack_1.ogg` | За Піднебесну! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/attack_2.ogg` | 杀！ (Мандаринська) | У бій! Дослівно «Бий!» | Вояк Піднебесної, озвучення | `zh_CN-chaowen-medium` | CC BY 4.0 |
| `chinese/attack_3.ogg` | За імператора! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/attack_4.ogg` | За наші брами! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/charge_1.ogg` | 冲啊！ (Мандаринська) | В атаку! | Вояк Піднебесної, озвучення | `zh_CN-chaowen-medium` | CC BY 4.0 |
| `chinese/charge_2.ogg` | Не розривай лави! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/order_1.ogg` | Слухаю наказ! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/order_2.ogg` | До строю! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/order_3.ogg` | Рушаємо! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/hurt_1.ogg` | Зачепили! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/hurt_2.ogg` | Тримаюся! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/kill_1.ogg` | Ворога здолано! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `chinese/kill_2.ogg` | Брама вільна! (Українська) | Збігається з реплікою українською | Вояк Піднебесної, український синтез, змінені тембр і темп | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Японія (`japanese`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `japanese/attack_1.ogg` | За даймьо! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/attack_2.ogg` | えい、えい、おう！ (Японська) | Ей, ей, о! Спільний бойовий вигук. | Япономовний вояк, озвучення | `ja_JP-kokoro-medium` | CC0 1.0 |
| `japanese/attack_3.ogg` | Честь понад життя! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/attack_4.ogg` | Биймося разом! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/charge_1.ogg` | いざ、行け！ (Японська) | Ну ж бо, уперед! | Япономовний вояк, озвучення | `ja_JP-kokoro-medium` | CC0 1.0 |
| `japanese/charge_2.ogg` | За наш дім! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/order_1.ogg` | Наказ почув! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/order_2.ogg` | До бою готовий! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/order_3.ogg` | Іду за вами! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/hurt_1.ogg` | Дістало! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/hurt_2.ogg` | Рана неглибока! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/kill_1.ogg` | Супротивник упав! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `japanese/kill_2.ogg` | Стрій тримається! (Українська) | Збігається з реплікою українською | Япономовний вояк, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

### Ромеї (`byzantine`)

| Файл у `voice/` | Текст і мова | Український переклад | Тембр і спосіб | Джерело Piper | Ліцензія |
| --- | --- | --- | --- | --- | --- |
| `byzantine/attack_1.ogg` | За Рим! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/attack_2.ogg` | Για τον βασιλιά! (Грецька) | За володаря! | Грекомовний ромей, озвучення | `el_GR-rapunzelina-medium` | CC BY 4.0 |
| `byzantine/attack_3.ogg` | За василевса! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/attack_4.ogg` | Стійте, ромеї! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/charge_1.ogg` | Κύριε ελέησον! (Грецька) | Господи, помилуй! | Грекомовний ромей, озвучення | `el_GR-rapunzelina-medium` | CC BY 4.0 |
| `byzantine/charge_2.ogg` | За мури наші! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/order_1.ogg` | Чую, воєводо! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/order_2.ogg` | Буде виконано! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/order_3.ogg` | Лави зімкнено! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/hurt_1.ogg` | Дістало мене! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/hurt_2.ogg` | Ще тримаюсь! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/kill_1.ogg` | Упав супостат! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |
| `byzantine/kill_2.ogg` | Рубежі встояли! (Українська) | Збігається з реплікою українською | Грекомовний ромей, український синтез із поправками тембру й темпу для ролі | `uk_UA-ukrainian_tts-medium` | CC0 1.0 |

## Етап 13.2

Додано по 30 реплік для дев’яти культур, 38 для розбійників і 12 спільних для простою. Спільні репліки лежать безпосередньо в `voice/`. У дев’яти культурних наборах є по чотири короткі репліки рідною для ігрової культури мовою з українським перекладом. Решта реплік українською. Для Русі чотири репліки мають стилізовану руську лексику в українській вимові. Для набору «Малі й савана» збережено стилізацію етапу 11.1: суахілі відтворено за фонетичним записом українською моделлю.

Налаштування А і Б призначено окремо для кожного набору. Українські тембри отримано зі змішаних голосових векторів зі змінами висоти, темпу й забарвлення. Для норвезьких реплік використано два голосові вектори, для решти одномовних моделей змінено висоту й темп між А і Б. Для розбійників додано м’яке насичення голосового сигналу. Тембри й культурні образи вигадані. Вимову носії мов не перевіряли.

Piper 1.9.2 синтезував репліки локально. FFmpeg зняв початкові паузи, скоригував висоту й темп, обмежив піки та закодував аудіо в моно Ogg Vorbis 44 100 Гц із цільовою гучністю −19 LUFS. Усі фрази тривають до 2,5 с. [Piper](https://github.com/OHF-Voice/piper1-gpl) · [Piper Voices](https://huggingface.co/rhasspy/piper-voices)

### Джерела й ліцензії етапу 13.2

Картки моделей і походження навчальних корпусів подано нижче. Для кліпів на основі корпусів CC BY 4.0 збережено атрибуцію. Зміни для цього мода включають синтез нових реплік, голосову обробку та кодування. [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

- `uk_UA-ukrainian_tts-medium`, 292 кліпів. Український корпус Ukrainian TTS, CC0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/uk/uk_UA/ukrainian_tts/medium/MODEL_CARD)
- `fr_FR-gilles-low`, 4 кліпів. French Single-speaker Speech Dataset від Bryan Park, CC0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/fr/fr_FR/gilles/low/MODEL_CARD)
- `no_NO-nvcc-medium`, 2 кліпів. Norwegian Voice Corpus, Språkbanken, CC0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/no/no_NO/nvcc/medium/MODEL_CARD)
- `no_NO-talesyntese-medium`, 2 кліпів. Norwegian Text-to-Speech Database, Språkbanken, CC0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/no/no_NO/talesyntese/medium/MODEL_CARD)
- `kk_KZ-iseke-x_low`, 4 кліпів. KazakhTTS від ISSAI, Nazarbayev University, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/kk/kk_KZ/iseke/x_low/MODEL_CARD) · [KazakhTTS](https://github.com/IS2AI/Kazakh_TTS)
- `ar_JO-clartts-medium`, 4 кліпів. ClArTTS, корпус класичної арабської, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/ar/ar_JO/clartts/medium/MODEL_CARD) · [ClArTTS](https://www.clartts.com/)
- `zh_CN-chaowen-medium`, 4 кліпів. OHF Voice Datasets, CC0. Базова модель Hi-Fi TTS, голос Cori Samuel, читач 92, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/zh/zh_CN/chaowen/medium/MODEL_CARD) · [OHF Voice Datasets](https://github.com/OHF-Voice/voice-datasets) · [Hi-Fi TTS](https://www.openslr.org/109/)
- `ja_JP-kokoro-medium`, 4 кліпів. Kokoro Speech Dataset від Kai Idam, читання LibriVox у суспільному надбанні, CC0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/ja/ja_JP/kokoro/medium/MODEL_CARD)
- `el_GR-rapunzelina-medium`, 4 кліпів. Greek Single-speaker Speech Dataset від Bryan Park, CC0. Базова модель Hi-Fi TTS, голос Cori Samuel, читач 92, CC BY 4.0. [Картка моделі](https://huggingface.co/rhasspy/piper-voices/blob/97f2183611472245675bc257b5849a85ad0e853e/el/el_GR/rapunzelina/medium/MODEL_CARD) · [Hi-Fi TTS](https://www.openslr.org/109/)

### Русь (`rus`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `rus/attack_5.ogg` | Ворог під городнею! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/attack_6.ogg` | Чужі під градом! | Українська, стилізація під Русь | Ворог під містом! | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/attack_7.ogg` | Дружина, до валу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/attack_8.ogg` | За київський град! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/charge_3.ogg` | Удармо разом, дружино! | Українська, стилізація під Русь | Атакуймо разом, дружино! | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/charge_4.ogg` | Налягай, дружино! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/order_4.ogg` | Волю княжу втямлю! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/order_5.ogg` | За вічевим словом! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/order_6.ogg` | Стяга не залишу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hurt_3.ogg` | Під кожухом пече! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hurt_4.ogg` | Рука заніміла! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hurt_5.ogg` | Ах, мій наруч! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/kill_3.ogg` | Повалив його біля валу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/kill_4.ogg` | Ще один поліг! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/kill_5.ogg` | Списа вже випустив! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hire_1.ogg` | Стаю в княжу дружину! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hire_2.ogg` | Служитиму граду! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/follow_1.ogg` | Слідом за воєводою! | Українська, стилізація під Русь | Йдіть за воєводою! | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/follow_2.ogg` | Прямо до городні! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hold_1.ogg` | Валу не здавай! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/hold_2.ogg` | Щити біля воріт! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/fire_1.ogg` | Стрілами понад вал! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/fire_2.ogg` | Лучники, на вал! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/downed_1.ogg` | Не лишай під тином... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/revived_1.ogg` | На ноги звів, спасибі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/death_1.ogg` | Князю, пом'яни... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/idle_1.ogg` | Борщ би зараз з печі. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/idle_2.ogg` | Над Дніпром мряка. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/idle_3.ogg` | Ех, меду б із льоху. | Українська, стилізація під Русь | От би меду з погреба. | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `rus/idle_4.ogg` | Де ж мій теплий кожух? | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Захід (`western`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `western/attack_5.ogg` | На броді чужі кольори! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/attack_6.ogg` | Les voilà près du gué ! | Французька | Ось вони біля броду! | Б | `fr_FR-gilles-low`, CC0 1.0 |
| `western/attack_7.ogg` | Варта, біля мосту! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/attack_8.ogg` | Під наші знамена! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/charge_3.ogg` | Chargez, chevaliers ! | Французька | Лицарі, в атаку! | А | `fr_FR-gilles-low`, CC0 1.0 |
| `western/charge_4.ogg` | Лицарі, з пагорба! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/order_4.ogg` | За словом сеньйора! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/order_5.ogg` | Щит під вашу руку! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/order_6.ogg` | Доручення прийняв! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hurt_3.ogg` | Ой, плече пробито! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hurt_4.ogg` | Дістали під латою! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hurt_5.ogg` | Клямка наруча трісла! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/kill_3.ogg` | Один герб долілиць! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/kill_4.ogg` | Збив його в рів! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/kill_5.ogg` | Брама знову наша! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hire_1.ogg` | Клянуся служити дому! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hire_2.ogg` | Прийміть мене, сеньйоре! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/follow_1.ogg` | Suivez la bannière ! | Французька | Ідіть за знаменом! | Б | `fr_FR-gilles-low`, CC0 1.0 |
| `western/follow_2.ogg` | За моїм прапорцем! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hold_1.ogg` | Стій біля підйомного мосту! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/hold_2.ogg` | Ворота тримати! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/fire_1.ogg` | Арбалети, до бійниць! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/fire_2.ogg` | Залп через рів! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/downed_1.ogg` | Мене під мостом знайдете... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/revived_1.ogg` | Поверну борг вам, лицарю! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/death_1.ogg` | Прощавай, моя веже... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/idle_1.ogg` | Ячмінний хліб зачерствів. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/idle_2.ogg` | У стайні тепліше. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `western/idle_3.ogg` | La soupe de fèves me plaît. | Французька | Мені смакує бобова юшка. | А | `fr_FR-gilles-low`, CC0 1.0 |
| `western/idle_4.ogg` | Дощ змив фарбу зі щита. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Північ (`northern`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `northern/attack_5.ogg` | Ворог коло причалу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/attack_6.ogg` | Se opp, fienden er her! | Норвезька | Стережіться, ворог тут! | Б | `no_NO-talesyntese-medium`, CC0 1.0 |
| `northern/attack_7.ogg` | Чужі весла в затоці! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/attack_8.ogg` | На камені за щити! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/charge_3.ogg` | Storm mot brygga! | Норвезька | На приступ до причалу! | А | `no_NO-talesyntese-medium`, CC0 1.0 |
| `northern/charge_4.ogg` | Налягайте, берегові! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/order_4.ogg` | Вашу волю почув, ярле! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/order_5.ogg` | Зійдемось біля човнів! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/order_6.ogg` | Приказ на плечі беру! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hurt_3.ogg` | Ох, бік під хутром! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hurt_4.ogg` | Суглоб палає! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hurt_5.ogg` | Ремінь на шоломі луснув! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/kill_3.ogg` | Упав між веслами! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/kill_4.ogg` | Відбили скелю! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/kill_5.ogg` | Більше не підведеться! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hire_1.ogg` | Я до твоєї дружини, ярле! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hire_2.ogg` | Мій щит вашому причалу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/follow_1.ogg` | Følg meg langs fjorden! | Норвезька | За мною вздовж фіорду! | Б | `no_NO-nvcc-medium`, CC0 1.0 |
| `northern/follow_2.ogg` | Веди загін за мною! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hold_1.ogg` | Тримай слизьку скелю! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/hold_2.ogg` | Стань поперек причалу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/fire_1.ogg` | Залп до чужого борту! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/fire_2.ogg` | Пускай понад воду! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/downed_1.ogg` | Як додому через фіорд?.. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/revived_1.ogg` | Ви витягли мене з води! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/death_1.ogg` | Фіорде, прощай... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/idle_1.ogg` | На фіорді білий вітер. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/idle_2.ogg` | Ковток меду зігрів би. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `northern/idle_3.ogg` | Fjorden ligger stille. | Норвезька | Фіорд затих. | А | `no_NO-nvcc-medium`, CC0 1.0 |
| `northern/idle_4.ogg` | Весло легше за цей щит. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Степ (`steppe`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `steppe/attack_5.ogg` | Пил на обрію, ворог! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/attack_6.ogg` | Жау келе жатыр! | Казахська | Ворог наближається! | Б | `kk_KZ-iseke-x_low`, CC BY 4.0 |
| `steppe/attack_7.ogg` | Чужі вершники! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/attack_8.ogg` | За табун і вільний степ! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/charge_3.ogg` | Шабуылға шығыңдар! | Казахська | Рушайте в атаку! | А | `kk_KZ-iseke-x_low`, CC BY 4.0 |
| `steppe/charge_4.ogg` | Вершники, на гряду! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/order_4.ogg` | Беру слід, кагане! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/order_5.ogg` | Коня вже осідлав! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/order_6.ogg` | Волю ханську знаю! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hurt_3.ogg` | П'яту обпекло! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hurt_4.ogg` | Аж стремено тремтить! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hurt_5.ogg` | Ох, дістали в стегно! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/kill_3.ogg` | Догнав біля кургану! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/kill_4.ogg` | Його кінь без вершника! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/kill_5.ogg` | Відбив останній наскок! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hire_1.ogg` | До твого табуна стаю! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hire_2.ogg` | Вершник до ваших лав! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/follow_1.ogg` | Маған еріңдер! | Казахська | Слідуйте за мною! | Б | `kk_KZ-iseke-x_low`, CC BY 4.0 |
| `steppe/follow_2.ogg` | Мій кінь знає брід! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hold_1.ogg` | Затримайся на гребені! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/hold_2.ogg` | Не кидайте коней! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/fire_1.ogg` | Пускай із сідла! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/fire_2.ogg` | Луки вгору за вітром! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/downed_1.ogg` | Ноги не чую в стремені... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/revived_1.ogg` | Коня мені, я підвівся! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/death_1.ogg` | Степе, прийми мене... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/idle_1.ogg` | Кумис у бурдюку зігрівся. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/idle_2.ogg` | Мій кінь чує бурю. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `steppe/idle_3.ogg` | Қымыз бар ма? | Казахська | Є кумис? | А | `kk_KZ-iseke-x_low`, CC BY 4.0 |
| `steppe/idle_4.ogg` | Скучив за димом юрти. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Схід (`eastern`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `eastern/attack_5.ogg` | Ворожа тінь на брамі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/attack_6.ogg` | العَدُوُّ عِنْدَ البَوَّابَة! | Арабська | Ворог біля брами! | Б | `ar_JO-clartts-medium`, CC BY 4.0 |
| `eastern/attack_7.ogg` | На перевалі засідка! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/attack_8.ogg` | Геть їх від криниці! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/charge_3.ogg` | هَيَّا إِلَى المَيْدَان! | Арабська | Мерщій на поле бою! | А | `ar_JO-clartts-medium`, CC BY 4.0 |
| `eastern/charge_4.ogg` | На схил, спішіть! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/order_4.ogg` | Воля еміра чинна! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/order_5.ogg` | Варту біля саду прийму! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/order_6.ogg` | Усе зрозумів, еміре! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hurt_3.ogg` | Ой, різонуло під ребром! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hurt_4.ogg` | Спис обпік долоню! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hurt_5.ogg` | Зап'ясток підвів! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/kill_3.ogg` | Впав у сухе русло! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/kill_4.ogg` | Бійницю відбито! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/kill_5.ogg` | Уже не займе криницю! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hire_1.ogg` | Еміре, моє слово тверде! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hire_2.ogg` | Служитиму при воротях! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/follow_1.ogg` | اِتَّبِعُونِي إِلَى البِئْر! | Арабська | За мною до криниці! | Б | `ar_JO-clartts-medium`, CC BY 4.0 |
| `eastern/follow_2.ogg` | За мною в тінь муру! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hold_1.ogg` | Не віддавай криниці! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/hold_2.ogg` | Стійте на перевалі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/fire_1.ogg` | Стріли вище муру! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/fire_2.ogg` | Пускай у сухе русло! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/downed_1.ogg` | Неси в затінок, брате... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/revived_1.ogg` | Знов на ногах, дякую! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/death_1.ogg` | Поховайте під оливою... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/idle_1.ogg` | Хліб і фініки знову. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/idle_2.ogg` | Пил сьогодні навіть у чаї. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `eastern/idle_3.ogg` | اِشْتَقْتُ إِلَى ظِلِّ النَّخِيل. | Арабська | Я скучив за тінню пальм. | А | `ar_JO-clartts-medium`, CC BY 4.0 |
| `eastern/idle_4.ogg` | Вдома тінь від абрикоса. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Малі й савана (`african`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `african/attack_5.ogg` | Чужі щити між акацій! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/attack_6.ogg` | Adui yuko pale! | Суахілі | Ворог он там! | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/attack_7.ogg` | Вороги коло глинища! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/attack_8.ogg` | За мансу й верхню браму! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/charge_3.ogg` | Shambulieni sasa! | Суахілі | Атакуйте зараз! | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/charge_4.ogg` | Налягай, вояки манси! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/order_4.ogg` | Мансо, заруку тримаю! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/order_5.ogg` | На варту до порога! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/order_6.ogg` | Гонець від манси, рушу! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hurt_3.ogg` | Ох, пальці звело! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hurt_4.ogg` | Щит мені руку забив! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hurt_5.ogg` | Коліно підкосилось! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/kill_3.ogg` | Один упав біля току! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/kill_4.ogg` | Відбили стежку до села! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/kill_5.ogg` | Вже його спис на землі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hire_1.ogg` | Мій щит до варти манси! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hire_2.ogg` | Домовились біля вогню! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/follow_1.ogg` | Nifuateni mtoni! | Суахілі | Ідіть за мною до річки! | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/follow_2.ogg` | За мною до акацій! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hold_1.ogg` | Стережіться біля току! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/hold_2.ogg` | Не відступай від глинищ! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/fire_1.ogg` | Стріли крізь суху траву! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/fire_2.ogg` | Лучники, уздовж тераси! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/downed_1.ogg` | Я тут, під акацією... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/revived_1.ogg` | Руки тремтять, та вже стою! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/death_1.ogg` | Хай дім пам'ятає... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/idle_1.ogg` | Просо підгоріло на дні. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/idle_2.ogg` | З Нігеру тягне прохолодою. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/idle_3.ogg` | Nimekumbuka nyumbani. | Суахілі | Я згадав про дім. | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `african/idle_4.ogg` | Гріється вода у глеку. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Китай (`chinese`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `chinese/attack_5.ogg` | Чужий стяг коло застави! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/attack_6.ogg` | 前面有敌人！ | Мандаринська | Ворог попереду! | Б | `zh_CN-chaowen-medium`, CC BY 4.0 |
| `chinese/attack_7.ogg` | Над баштою ворожий дим! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/attack_8.ogg` | До Великої стіни! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/charge_3.ogg` | 冲上去！ | Мандаринська | Кидайтесь уперед! | А | `zh_CN-chaowen-medium`, CC BY 4.0 |
| `chinese/charge_4.ogg` | Варта імператора, вперед! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/order_4.ogg` | Зрозумів, наміснику! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/order_5.ogg` | Наказ занесу до вежі! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/order_6.ogg` | Рушаю до башти! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hurt_3.ogg` | Під панцирем боляче! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hurt_4.ogg` | Ох, зачепило зап'ясток! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hurt_5.ogg` | Влучили між пластин! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/kill_3.ogg` | Впав біля сходів! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/kill_4.ogg` | Ворожий стяг опустився! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/kill_5.ogg` | Дістали на гребені муру! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hire_1.ogg` | Стаю до імператорської варти! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hire_2.ogg` | Служитиму на заставі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/follow_1.ogg` | 跟我过桥！ | Мандаринська | За мною через міст! | Б | `zh_CN-chaowen-medium`, CC BY 4.0 |
| `chinese/follow_2.ogg` | За мною до сходів! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hold_1.ogg` | Тримати сходи башти! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/hold_2.ogg` | Не сходь зі стіни! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/fire_1.ogg` | Лучники, понад бруствером! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/fire_2.ogg` | Пускати з верхньої вежі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/downed_1.ogg` | Мене зніміть зі сходів... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/revived_1.ogg` | Ще варту відстою! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/death_1.ogg` | Додому, до рисових терас... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/idle_1.ogg` | Рису б із гарячим чаєм. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/idle_2.ogg` | Зі стіни видно ранковий туман. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `chinese/idle_3.ogg` | 想喝口热茶。 | Мандаринська | Хочу ковток гарячого чаю. | А | `zh_CN-chaowen-medium`, CC BY 4.0 |
| `chinese/idle_4.ogg` | Бамбук у дворі не стихає. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Японія (`japanese`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `japanese/attack_5.ogg` | Чужі списи біля торії! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/attack_6.ogg` | 敵が来たぞ！ | Японська | Ворог прийшов! | Б | `ja_JP-kokoro-medium`, CC0 1.0 |
| `japanese/attack_7.ogg` | Чатовий помітив рух! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/attack_8.ogg` | За дім нашого даймьо! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/charge_3.ogg` | 攻めかかれ！ | Японська | Ідіть на приступ! | А | `ja_JP-kokoro-medium`, CC0 1.0 |
| `japanese/charge_4.ogg` | Щільніше, йдіть за стягом! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/order_4.ogg` | Даймьо, слово виконаю! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/order_5.ogg` | Чекаю біля бамбуку! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/order_6.ogg` | Послужу при перевалі! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hurt_3.ogg` | Рана під шнурівкою! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hurt_4.ogg` | Ой, моя гомілка! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hurt_5.ogg` | Зачепили край панцира! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/kill_3.ogg` | Упав під брамою! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/kill_4.ogg` | Успів перехопити спис! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/kill_5.ogg` | Відступили від торії! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hire_1.ogg` | Беру службу в даймьо! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hire_2.ogg` | Настав час моєї варти! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/follow_1.ogg` | 我についてこい！ | Японська | Ідіть слідом за мною! | Б | `ja_JP-kokoro-medium`, CC0 1.0 |
| `japanese/follow_2.ogg` | За мною бамбуковим гаєм! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hold_1.ogg` | Стій коло храмової брами! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/hold_2.ogg` | Тримай цю сходинку! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/fire_1.ogg` | Поверх бамбуку, пускай! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/fire_2.ogg` | Лучники, візьміть схил! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/downed_1.ogg` | Знесіть мене до храму... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/revived_1.ogg` | Можу знов ступити! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/death_1.ogg` | Мій дім за горами... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/idle_1.ogg` | Холодний рис у торбині. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/idle_2.ogg` | Туман сховав кедри. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `japanese/idle_3.ogg` | 温かい飯が恋しい。 | Японська | Скучив за гарячою їжею. | А | `ja_JP-kokoro-medium`, CC0 1.0 |
| `japanese/idle_4.ogg` | Пора лагодити шнурівку. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Ромеї (`byzantine`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `byzantine/attack_5.ogg` | Ворог на дорозі до порту! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/attack_6.ogg` | Ο εχθρός έρχεται! | Грецька | Ворог насувається! | Б | `el_GR-rapunzelina-medium`, CC BY 4.0 |
| `byzantine/attack_7.ogg` | Ворог під Феодосієвим муром! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/attack_8.ogg` | Ромеї, зберіть щити! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/charge_3.ogg` | Ορμήστε στα τείχη! | Грецька | Кидайтесь на мури! | А | `el_GR-rapunzelina-medium`, CC BY 4.0 |
| `byzantine/charge_4.ogg` | Відкинь їх до гавані! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/order_4.ogg` | Стратиже, волю почув! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/order_5.ogg` | Беру варту від дуки! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/order_6.ogg` | Зберу решту ромеїв! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hurt_3.ogg` | Пробили перев'язь! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hurt_4.ogg` | Ой, під лопаткою пече! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hurt_5.ogg` | Під лускою дістали! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/kill_3.ogg` | Впав проти морської брами! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/kill_4.ogg` | Відбили дорогу до порту! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/kill_5.ogg` | Його важкий щит впав! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hire_1.ogg` | Присягаю перед стратигом! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hire_2.ogg` | Мій щит служить ромеям! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/follow_1.ogg` | Πίσω μου, προς την πύλη! | Грецька | За мною до воріт! | Б | `el_GR-rapunzelina-medium`, CC BY 4.0 |
| `byzantine/follow_2.ogg` | Ідіть за мною до пристані! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hold_1.ogg` | Тримай пост біля палати! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/hold_2.ogg` | Стійте біля морської брами! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/fire_1.ogg` | Вогонь по гавані! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/fire_2.ogg` | Ціль за підмурком! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/downed_1.ogg` | Підведіть мене до муру... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/revived_1.ogg` | Знову чую дзвони! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/death_1.ogg` | Господи, прийми... | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/idle_1.ogg` | Пахне оливою з гавані. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/idle_2.ogg` | Золотий Ріг сьогодні тихий. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `byzantine/idle_3.ogg` | Μου λείπει το ψωμί μας. | Грецька | Я скучив за нашим хлібом. | А | `el_GR-rapunzelina-medium`, CC BY 4.0 |
| `byzantine/idle_4.ogg` | Після варти по хліб. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Розбійники (`bandit`)

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `bandit/attack_1.ogg` | Гаманець або життя! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/attack_2.ogg` | Чужі торби на дорозі! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/attack_3.ogg` | Отамане, тут багаті! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/attack_4.ogg` | З воза, хутко! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/attack_5.ogg` | На них, за перегином! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/attack_6.ogg` | Лишайтесь коло воза! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/charge_1.ogg` | Гей, братво, навались! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/charge_2.ogg` | Подайся на греблю! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/charge_3.ogg` | Жени їх до балки! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/order_1.ogg` | Ховай золото! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/order_2.ogg` | Зроблю, отамане! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/order_3.ogg` | Втямив, тільки тихо! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/order_4.ogg` | Стривай, вузол затягну! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hurt_1.ogg` | Тьху, болить під поясом! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hurt_2.ogg` | Мені в лікоть прилетіло! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hurt_3.ogg` | Ой, чобота пробило! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hurt_4.ogg` | Куртку розпанахали! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/kill_1.ogg` | Оце здобич! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/kill_2.ogg` | Варта більше не завадить! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/kill_3.ogg` | Тепер віз наш! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/kill_4.ogg` | Бач, як тихо стало! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hire_1.ogg` | Ділимо чесно, вступаю! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hire_2.ogg` | Дай ніж та місце біля вогню! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hire_3.ogg` | Візьмете до ватаги? | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/follow_1.ogg` | За мною, уздовж байраку! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/follow_2.ogg` | Покажу стежку до сховку! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hold_1.ogg` | Стережи награбоване! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/hold_2.ogg` | Заступи дорогу возу! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/fire_1.ogg` | Пускай з-за колоди! | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/fire_2.ogg` | Знімай варту з пагорба! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/downed_1.ogg` | Ніби ноги чужі... | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/revived_1.ogg` | О, ще побачу наш байрак! | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/death_1.ogg` | Не кидайте мого ножа... | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/idle_1.ogg` | Отаман наш перець ховає. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/idle_2.ogg` | Горіхів би з дороги. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/idle_3.ogg` | Мене той віз не обжене. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/idle_4.ogg` | Не сідай на мій каптур. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `bandit/idle_5.ogg` | Сніг усі сліди сховає. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |

### Спільні репліки

| Файл у `voice/` | Репліка | Мова | Український переклад | Тембр | Модель і ліцензія |
| --- | --- | --- | --- | --- | --- |
| `idle_1.ogg` | Сонце вже за возами. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_2.ogg` | Загубив гребінець у сіні. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_3.ogg` | Ремінець дощем розмочило. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_4.ogg` | Хто забрав мій казанок? | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_5.ogg` | У болоті чобіт лишив. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_6.ogg` | Овес для коня приховав. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_7.ogg` | Піч у вартівні гасне. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_8.ogg` | Зварили б юшку на всіх. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_9.ogg` | На порозі мокра солома. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_10.ogg` | Десятий вузол на мотузці. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_11.ogg` | Коваль ще не вернувся. | Українська | · | А | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
| `idle_12.ogg` | Зорі над дахами ясні. | Українська | · | Б | `uk_UA-ukrainian_tts-medium`, CC0 1.0 |
