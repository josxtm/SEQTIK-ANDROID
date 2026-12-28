"""Rebind the archived R4 tests to R5's custom dialogs, retaining assertions."""
from pathlib import Path
out=Path('out/regression-r5');out.mkdir(parents=True,exist_ok=True)
s=Path('TestStudioR4.java').read_text()
s=s.replace('static android.app.AlertDialog dialog(){','static SeqDialog dialog(){').replace('var v=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();','var v=(SeqDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();')
s=s.replace('var box=dialog();var l=box.getListView();assertNotNull(l);\n        l.performItemClick(null,i,l.getAdapter().getItemId(i));\n        box.dismiss();','var box=dialog();assertTrue(i<box.choices.size());\n        box.choices.get(i).performClick();\n        if(box.isShowing())box.dismiss();')
s=s.replace('box.getButton(-1).performClick()','box.accept.performClick()')
s=s.replace('f.tap(35,24);chooseItem(3);assertTrue(a.light);','f.tap(35,24);chooseItem(8);assertTrue(a.light);')
# Robolectric may remeasure the Activity after closing a custom window and
# restoring its insets. Touch coordinates in the actual Desk are view-relative.
s=s.replace('x*1.5f,y*1200/720,0','x*d.getWidth()/1280f,y*d.getHeight()/720f,0')
s=s.replace('void draw(){d.draw(new Canvas(image));}','void draw(){d.layout(0,0,1920,1200);d.draw(new Canvas(image));}')

# Legacy direct-add invokes instrument grid with selected track. Same order.
(out/'TestStudioR4.java').write_text(s)
s=Path('TestMixerR4.java').read_text().replace('org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()','org.robolectric.shadows.ShadowDialog.getLatestDialog()')
(out/'TestMixerR4.java').write_text(s.replace('evidence/gui-r4','evidence/gui-r5'))
for n in ('TestRollR4.java','TestHelpR4.java','TestViewportTouchR3.java','TestTransportR3.java'):
    (out/n).write_text(Path(n).read_text().replace('evidence/gui-r4','evidence/gui-r5'))
# Fixture's screenshots must not overwrite previously published R4.
p=out/'TestStudioR4.java';p.write_text(p.read_text().replace('evidence/gui-r4','evidence/gui-r5'))
