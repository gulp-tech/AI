"""Train Nova's task router on CPU, without collecting user messages."""
import math, random, re, json
from pathlib import Path

# Each row defines independent templates for one task family. Never augment the test set.
rows = [
    'привет|кто ты|как дела|расскажи историю|что ты умеешь|сколько времени|какая погода|кто создал компьютер|помоги мне|что такое интернет|поговорим|как тебя зовут|придумай название|как установить приложение|расскажи о себе|игра хорошая|спасибо|объясни почему небо голубое|как играть|переведи текст',
    'найди ошибку|исправь баг|почему не работает код|падает при запуске|выдает исключение|исправь мой код|игра вылетает|ошибка в плагине|исправь ошибку python|не запускается сайт|почини скрипт|сломалась игра|исправь этот код|не работает кнопка|помоги отладить программу|почему возникает ошибка|исправить баги|ошибка сборки|найди баг в коде|почини игру|диагностика сбоя программы|баг при запуске приложения|помоги разобраться с багом|в программе исключение',
    'создай игру|сделай змейку|напиши игру для телефона|создай веб игру|сделай платформер|напиши игру на javascript|игру на html|создай игру с управлением|разработай игру|добавь очки в игру|сделай кликер|создай игру в браузере|сделай игру про гонки|напиши аркаду|игру про космос|сделай игру для андроид|реализуй игру со свайпами|добавь уровни в игру|хочу игру|игру на python|гонки с управлением наклоном|реализуй гоночную игру|сделай гонки в браузере|автогонки для андроид',
    'напиши плагин на paper|создай плагин майнкрафт|сделай мод minecraft|плагин на spigot|напиши аддон для бедрок|скрипт bedrock|плагин для сервера|создай плагин для bukkit|добавь команду в плагин|сделай плагин java|плагин с командами|плагин для майнкрафта|minecraft plugin|плагин с конфигом|создай мод для forge|скрипт minecraft server|команда для paper|создай плагин на донат|плагин на кланы|сделай mcpack',
    'напиши код|создай программу на python|напиши бота|сделай сайт|напиши скрипт|реализуй функцию|напиши алгоритм|создай приложение|напиши класс java|сделай калькулятор|телеграм бот|сделай бота на питоне|код на javascript|сделай страницу html|создай api|напиши парсер|реализуй сортировку|напиши программу|добавь кнопку|сделай форму входа|программирование на python|программа для подсчета суммы|простая программа на java|python скрипт для расчётов',
    'смонтируй ролик|монтаж видео|обрезать видео|сделай клип|стиль монтажа|подбери переходы|монтаж шортс|склей видео|темп монтажа|видеомонтаж|как монтировать ролики|тренды видеомонтажа|сценарий ролика|план монтажа|нарезка видео|как сделать эдит|кадры для клипа|сделай монтаж|смонтировать видео|видео под музыку',
]
held_out = [
    'добрый вечер|расскажи анекдот|как у тебя дела|что такое облако|назови столицу',
    'почини этот сайт|плагин вылетает при запуске|почему скрипт не работает|исправь ошибку в игре|где баг в программе',
    'создай гонки для телефона|напиши мне игру про кота|сделай игру про танки|добавь в игру врагов|хочу аркаду',
    'хочу плагин с правами|создай аддон minecraft|плагин для paper 1.21|добавь в плагин кланы|мод для майнкрафта',
    'напиши функцию на питоне|программа на python|сделай телеграм бота|создай сайт визитку|напиши код калькулятора',
    'смонтируй видео|предложи стиль монтажа|обрежь ролик|монтаж для reels|как склеить видео',
]
def tokens(s):
    words=re.findall('[а-яёa-z0-9]+',s.lower())
    return {w for w in words if len(w)>2}|{w[i:i+4] for w in words for i in range(len(w)-3)}

rng=random.Random(46)
train=[(tokens(s),y) for y,row in enumerate(rows) for s in row.split('|')]
vocab=sorted(set.union(*(x for x,y in train)))
index={word:i for i,word in enumerate(vocab)}
hidden=12
A=[[rng.uniform(-.1,.1) for _ in range(hidden)] for _ in vocab]
B=[[rng.uniform(-.1,.1) for _ in range(hidden)] for _ in rows]
def run(x,y=None):
    ids=sorted(index[w] for w in x if w in index)
    scale=math.sqrt(max(1,len(ids)))
    h=[math.tanh(sum(A[i][j] for i in ids)/scale) for j in range(hidden)]
    ex=[math.exp(sum(v*z for v,z in zip(row,h))) for row in B]
    probs=[v/sum(ex) for v in ex]
    if y is None:
        k=probs.index(max(probs));return k if probs[k]>=.65 else 0
    grad=[p-(k==y) for k,p in enumerate(probs)]
    for j,z in enumerate(h):
        delta=sum(g*row[j] for g,row in zip(grad,B))*(1-z*z)/scale
        for i in ids:A[i][j]-=.09*delta
        for g,row in zip(grad,B):row[j]-=.09*g*z

for epoch in range(55):
    rng.shuffle(train)
    for x,y in train:run(x,y)
correct=0
for y,row in enumerate(held_out):
    for s in row.split('|'):
        pred=run(tokens(s));correct+=pred==y
        if pred!=y:print('miss:',s, pred, 'expected',y)
print('Held-out accuracy:',correct,'/ 30')
assert correct>=28
# Fixed precision plain text for the offline Android runtime.
with Path('runtime/tasks.tsv').open('w') as f:
    for word,vec in zip(['#']*len(B)+vocab,B+A):
        print(word,*(f'{w:.6f}' for w in vec),sep='\t',file=f)
