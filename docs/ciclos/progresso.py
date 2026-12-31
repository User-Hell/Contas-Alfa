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
for key,form,*steps in rows("etapas.txt"):
    assert key in screens and steps
    for i,step in enumerate(steps + ['Revisão', 'Confirmação de sucesso'],1):
        # O destino de entrada já é a primeira etapa.
        screens[key if i == 1 else f'{key}/e{i:02}'] = f'{form} · {step}'
for route,*names in rows("paineis.txt"):
    assert route in routes
    for i,name in enumerate(names,1):
        assert f'{route}/p{i:02}' not in screens
        screens[f'{route}/p{i:02}'] = name
assert len(rows('criterios.txt')) == 15
targets = dict.fromkeys(screens, 15)
for screen,num,issue in rows('extensoes.txt'):
    assert issue.strip() and int(num) == targets[screen] + 1
    targets[screen] = int(num)
results = {}
for screen,num,verdict,proof,reason in rows('evidencias.txt'):
    assert screen in screens and 1 <= int(num) <= targets[screen] and proof and reason
    assert verdict in ('ok','pendente','corrigido','inaplicável')
    results[screen,int(num)] = verdict
table = ['|ID|Tela ou fluxo|Inspecionadas|Resolvidas|Próxima aberta|','|---|---|---:|---:|---:|']
for key,name in screens.items():
    done = [n for (k,n) in results if k == key]
    missing = [n for n in range(1,targets[key]+1) if results.get((key,n)) not in ('ok','inaplicável')]
    table.append(f"|{key}|{name}|{len(done)}/{targets[key]}|{targets[key]-len(missing)}/{targets[key]}|{min(missing,default='—')}|")
(root/'MATRIZ.md').write_text('\n'.join(table)+'\n')
print(len(screens),'telas e fluxos;',len(results),'inspeções distintas de',sum(targets.values()))
