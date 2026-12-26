import java.nio.file.*
import java.nio.file.StandardCopyOption.*

/** Single writer. Keep the last validated revision for explicit rollback. */
class Store(private val directory:Path) {
    private val current=directory.resolve("current.json")
    private val backup=directory.resolve("previous.json")
    private fun read(p:Path):Score {
        require(Files.size(p) in 1..4194304)
        return Multi.decode(Files.readAllBytes(p))
    }
    fun open()=read(current)
    fun recover()=read(backup)
    private fun replace(path:Path,s:Score) {
        val temp=Files.createTempFile(directory,"score",".tmp")
        try {
            Files.write(temp,Multi.encode(s))
            require(read(temp)==s)
            Files.move(temp,path,ATOMIC_MOVE,REPLACE_EXISTING)
        } finally { Files.deleteIfExists(temp) }
    }
    @Synchronized fun save(s:Score,expected:Long?) {
        Multi.validate(s)
        if(Files.exists(current)) {
            val old=open()
            require(old.id==s.id && expected==old.revision && s.revision>old.revision && old.original==s.original)
            replace(backup,old)
        } else require(expected==null)
        replace(current,s)
    }
}
