import ast, re, subprocess

def answer(*args):
    prompt=subprocess.check_output(['java','-cp','tests','tech.gulp.coder.AnswerProbe',*args],text=True)
    out=subprocess.check_output(['engine/bin/llama-simple','-m','assets/model.gguf','-ngl','0','-n','512',prompt],stderr=subprocess.DEVNULL,text=True,timeout=180).strip()
    print('::notice::'+out[:600].replace('%','%25').replace('\n','%0A').replace('\r','%0D'),flush=True)
    return out

note=answer('Напиши короткое сообщение коллеге: встреча перенесена с 14:00 на 16:30. Не добавляй причину.')
edit=answer('Перепиши короче, сохрани место и время.','Пригласи Иру на встречу в кафе Мир к 17:30.','Ира, приглашаю тебя на нашу встречу в кафе Мир. Начинаем в 17:30.')
code=answer('Напиши функцию на Python с именем square, которая возвращает квадрат числа. Только код.')
html=answer('Создай APK: простой калькулятор скидки по цене и проценту. Не более 30 строк HTML.')
checks={'message':'16:30' in note and 'встреч' in note.lower() and len(note)<300,'edit':'Ира' in edit and len(edit)<64 and '17:30' in edit and 'мир' in edit.lower(),'html':'</html>' in html.lower() and '<input' in html.lower() and '<script' in html.lower()}
block=re.search(r'```(?:python|py)?\s*\n(.*?)```',code,re.S)
try:
    tree=ast.parse(block.group(1) if block else code)
    checks['python']=any(isinstance(n,ast.FunctionDef) and n.name=='square' and any(isinstance(x,ast.Return) for x in ast.walk(n)) for n in tree.body)
except SyntaxError: checks['python']=False
print('::notice::'+str(checks))
assert all(checks.values()),checks
