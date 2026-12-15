"""Separate regression queries, not used by train_router.py."""
from train_router import run, tokens

cases = [
    ('как сварить суп', 'что такое туман', 'посоветуй книгу'),
    ('выдает ошибку при старте игры', 'разберись с багом', 'почему сайт не работает'),
    ('создай игру про полеты', 'сделай гонки с таймером', 'напиши платформер с прыжками'),
    ('аддон на bedrock для друзей', 'добавь команду в плагин spigot', 'minecraft мод на мебель'),
    ('напиши скрипт для конвертации валюты', 'реализуй функцию поиска', 'создай страницу для магазина'),
    ('монтаж коротких интервью', 'видео нарезка с переходами', 'помоги смонтировать видео для блога'),
]
correct = 0
for i, row in enumerate(cases):
    for query in row:
        pred = run(tokens(query))
        correct += pred == i
        if pred != i:
            print('Miss:', query, pred, 'expected', i)
print('Additional cases:', correct, '/', sum(map(len, cases)))
assert correct == sum(map(len, cases))
