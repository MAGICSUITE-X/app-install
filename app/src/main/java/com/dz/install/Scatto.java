// 28/12/2026 (Daniel): un campo file con "capture" (DISPENSA, «Scatta») apre la fotocamera e non la galleria.
// L'app della fotocamera scrive la foto qui, nella memoria temporanea dell'app: niente permessi e niente copie in galleria.
// Porta chiusa alle altre app (exported=false): ci arriva solo la fotocamera, col permesso dato per quella foto.
package com.dz.install;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

public class Scatto extends ContentProvider {

  static File cartella(Context c) {
    return new File(c.getCacheDir(), "scatti");
  }

  /** Prepara il file vuoto della prossima foto e cancella quelle di oltre un giorno (la pagina puo tenerne piu d'una prima di mandarle). */
  static Uri nuovo(Context c) throws IOException {
    File d = cartella(c);
    File[] vecchi = d.listFiles();
    if (vecchi != null) for (File f : vecchi) if (System.currentTimeMillis() - f.lastModified() > 86400000L) f.delete();
    if (!d.isDirectory() && !d.mkdirs()) throw new IOException("cartella delle foto");
    String nome = "foto-" + System.currentTimeMillis() + ".jpg";
    if (!new File(d, nome).createNewFile()) throw new IOException("file della foto");
    return new Uri.Builder().scheme("content").authority(c.getPackageName() + ".scatto").appendPath(nome).build();
  }

  /** La fotocamera ha scritto davvero qualcosa? */
  static boolean piena(Context c, Uri u) {
    return new File(cartella(c), u.getLastPathSegment()).length() > 0;
  }

  private File file(Uri u) throws FileNotFoundException {
    String n = u.getLastPathSegment();
    if (n == null || !n.matches("foto-\\d+\\.jpg")) throw new FileNotFoundException("foto non prevista");
    return new File(cartella(getContext()), n);
  }

  @Override
  public boolean onCreate() {
    return true;
  }

  @Override
  public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException {
    return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.parseMode(modo));
  }

  @Override
  public String getType(Uri u) {
    return "image/jpeg";
  }

  @Override
  public Cursor query(Uri u, String[] colonne, String s, String[] a, String o) {
    File f;
    try {
      f = file(u);
    } catch (FileNotFoundException e) {
      return null;
    }
    if (colonne == null) colonne = new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
    Object[] r = new Object[colonne.length];
    for (int k = 0; k < r.length; k++) {
      if (OpenableColumns.DISPLAY_NAME.equals(colonne[k])) r[k] = f.getName();
      else if (OpenableColumns.SIZE.equals(colonne[k])) r[k] = f.length();
    }
    MatrixCursor c = new MatrixCursor(colonne, 1);
    c.addRow(r);
    return c;
  }

  @Override
  public Uri insert(Uri u, ContentValues v) {
    return null;
  }

  @Override
  public int update(Uri u, ContentValues v, String s, String[] a) {
    return 0;
  }

  @Override
  public int delete(Uri u, String s, String[] a) {
    return 0;
  }
}
