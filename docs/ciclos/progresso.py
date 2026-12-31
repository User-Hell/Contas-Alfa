"""Gera o quadro só a partir de observações registradas, sem inferir aprovação do CI."""
from pathlib import Path
from csv import reader
root = Path(__file__).parent
def rows(name):
    return list(reader((root/name).read_text().splitlines(),delimiter='|'))
routes = dict(rows('rotas.txt'))
screens = routes.copy()
for route,*names in rows('fluxos.txt'):
    assert route in routes
    for i,name in enumerate(names,1):
        screens[f'{route}/{i:02}'] = name
assert len(rows('criterios.txt')) == 30
results = {}
for screen,num,verdict,proof,reason in rows('evidencias.txt'):
    assert screen in screens and 1 <= int(num) <= 30 and proof and reason
    assert verdict in ('ok','pendente','corrigido','inaplicável')
    results[screen,int(num)] = verdict
table = ['|ID|Tela ou fluxo|Inspecionadas|Resolvidas|Próxima aberta|','|---|---|---:|---:|---:|']
for key,name in screens.items():
    done = [n for (k,n) in results if k == key]
    missing = [n for n in range(1,31) if results.get((key,n)) not in ('ok','inaplicável')]
    table.append(f"|{key}|{name}|{len(done)}/30|{30-len(missing)}/30|{min(missing,default='—')}|")
(root/'MATRIZ.md').write_text('\n'.join(table)+'\n')
print(len(screens),'telas e fluxos;',len(results),'inspeções distintas de',30*len(screens))
