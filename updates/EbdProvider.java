package br.com.cadernobiblico.pro;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
/** Only a specific granted URI may expose a saved lesson file. No writes. */
public final class EbdProvider extends ContentProvider {
 @Override public boolean onCreate(){return true;}
 private String[] lookup(Uri uri)throws FileNotFoundException{if(uri.getPathSegments().size()!=1)throw new FileNotFoundException();long id;try{id=Long.parseLong(uri.getLastPathSegment());}catch(Exception e){throw new FileNotFoundException();}Store store=new Store(getContext());try{EbdFiles.ensure(store.getWritableDatabase());try(Cursor c=store.getReadableDatabase().rawQuery("SELECT title,path,kind FROM ebd_files WHERE id=?",new String[]{""+id})){if(!c.moveToFirst())throw new FileNotFoundException();File f=new File(c.getString(1));try{if(!EbdFiles.dir(getContext()).getCanonicalFile().equals(f.getCanonicalFile().getParentFile())||!f.isFile())throw new FileNotFoundException();}catch(IOException e){throw new FileNotFoundException();}return new String[]{c.getString(0),f.getAbsolutePath(),c.getString(2)};}}finally{store.close();}}
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException();return ParcelFileDescriptor.open(new File(lookup(uri)[1]),ParcelFileDescriptor.MODE_READ_ONLY);}
 @Override public String getType(Uri uri){try{return EbdFiles.mime(lookup(uri)[2]);}catch(FileNotFoundException e){return null;}}
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);try{String[] data=lookup(uri);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=data[0];else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=new File(data[1]).length();}c.addRow(row);}catch(FileNotFoundException ignored){}return c;}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
