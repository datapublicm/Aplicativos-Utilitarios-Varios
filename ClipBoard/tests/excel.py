from openpyxl import load_workbook
w=load_workbook('/tmp/clipboard-test.xlsx')
s=w['Registros']
assert s['C2'].value=='https://vt.tiktok.com/x/\nLínea, "ñ" & <texto>'
assert s['C3'].value=='=1+1' and s['C3'].data_type=='s'
assert s['E2'].value=='Serie Dragon' and s['F2'].value=='Saga Z'
assert s.max_row==3 and s.max_column==8
print('Excel validated independently with openpyxl; formulas not executed')
