package com.example.cape.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class User(
    val id: Long = 0,
    val username: String = "",
    val password: String = "",
    val nickname: String = "",
    val bio: String = "这个人很懒，什么都没写~",
    val avatarRes: Int = 0,
    val phone: String = ""
)

data class Post(
    val id: Long = 0,
    val author: String = "",
    val avatarRes: Int = 0,
    val content: String = "",
    val imageUri: String? = null,
    val topicName: String = "",
    val time: Long = System.currentTimeMillis(),
    var likeCount: Int = 0,
    var commentCount: Int = 0,
    var isLiked: Boolean = false,
    val isAnonymous: Boolean = false,
    val userId: String = "default_user"
) {
    val displayAuthor: String get() = if (isAnonymous) "匿名用户" else author
}

data class Comment(
    val id: Long = 0,
    val postId: Long = 0,
    val author: String = "",
    val content: String = "",
    val time: Long = System.currentTimeMillis(),
    val userId: String = "default_user"
)

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_USERS_TABLE)
        db.execSQL(CREATE_POSTS_TABLE)
        db.execSQL(CREATE_COMMENTS_TABLE)
        seedData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS comments")
        db.execSQL("DROP TABLE IF EXISTS posts")
        db.execSQL("DROP TABLE IF EXISTS users")
        onCreate(db)
    }

    fun registerUser(username: String, password: String, nickname: String): Long {
        val existing = readableDatabase.query(
            "users", arrayOf("id"), "username = ?", arrayOf(username),
            null, null, null
        )
        if (existing.use { it.moveToFirst() }) {
            existing.close()
            return -1L
        }
        val values = ContentValues().apply {
            put("username", username)
            put("password", password)
            put("nickname", nickname)
            put("bio", "这个人很懒，什么都没写~")
            put("avatarRes", 0)
        }
        return writableDatabase.insert("users", null, values)
    }

    fun loginUser(username: String, password: String): User? {
        val cursor = readableDatabase.query(
            "users", null, "username = ? AND password = ?", arrayOf(username, password),
            null, null, null
        )
        cursor.use {
            return if (it.moveToFirst()) cursorToUser(it) else null
        }
    }

    fun getUserById(userId: Long): User? {
        val cursor = readableDatabase.query(
            "users", null, "id = ?", arrayOf(userId.toString()),
            null, null, null
        )
        cursor.use {
            return if (it.moveToFirst()) cursorToUser(it) else null
        }
    }

    fun updateUserProfile(userId: Long, nickname: String, bio: String) {
        val values = ContentValues().apply {
            put("nickname", nickname)
            put("bio", bio)
        }
        writableDatabase.update("users", values, "id = ?", arrayOf(userId.toString()))
    }

    private fun cursorToUser(cursor: android.database.Cursor): User {
        return User(
            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
            username = cursor.getString(cursor.getColumnIndexOrThrow("username")),
            password = cursor.getString(cursor.getColumnIndexOrThrow("password")),
            nickname = cursor.getString(cursor.getColumnIndexOrThrow("nickname")),
            bio = cursor.getString(cursor.getColumnIndexOrThrow("bio")),
            avatarRes = cursor.getInt(cursor.getColumnIndexOrThrow("avatarRes")),
            phone = ""
        )
    }

    fun getPostsByTopic(topicName: String): List<Post> {
        val posts = mutableListOf<Post>()
        val cursor = readableDatabase.query(
            "posts", null, "topicName = ?", arrayOf(topicName),
            null, null, "time DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                posts.add(cursorToPost(it))
            }
        }
        return posts
    }

    fun getPostById(postId: Long): Post? {
        val cursor = readableDatabase.query(
            "posts", null, "id = ?", arrayOf(postId.toString()),
            null, null, null
        )
        cursor.use {
            return if (it.moveToFirst()) cursorToPost(it) else null
        }
    }

    fun getComments(postId: Long): List<Comment> {
        val comments = mutableListOf<Comment>()
        val cursor = readableDatabase.query(
            "comments", null, "postId = ?", arrayOf(postId.toString()),
            null, null, "time ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                comments.add(cursorToComment(it))
            }
        }
        return comments
    }

    fun insertPost(post: Post): Long {
        val values = ContentValues().apply {
            put("author", post.author)
            put("avatarRes", post.avatarRes)
            put("content", post.content)
            put("imageUri", post.imageUri)
            put("topicName", post.topicName)
            put("time", post.time)
            put("likeCount", post.likeCount)
            put("commentCount", post.commentCount)
            put("isLiked", if (post.isLiked) 1 else 0)
            put("isAnonymous", if (post.isAnonymous) 1 else 0)
            put("userId", post.userId)
        }
        return writableDatabase.insert("posts", null, values)
    }

    fun insertComment(comment: Comment): Long {
        val values = ContentValues().apply {
            put("postId", comment.postId)
            put("author", comment.author)
            put("content", comment.content)
            put("time", comment.time)
            put("userId", comment.userId)
        }
        val id = writableDatabase.insert("comments", null, values)
        writableDatabase.execSQL("UPDATE posts SET commentCount = commentCount + 1 WHERE id = ?", arrayOf(comment.postId))
        return id
    }

    fun toggleLike(postId: Long): Boolean {
        val cursor = readableDatabase.query(
            "posts", arrayOf("isLiked"), "id = ?", arrayOf(postId.toString()),
            null, null, null
        )
        val isLiked = cursor.use { it.moveToFirst() && it.getInt(0) == 1 }
        val newLiked = if (isLiked) 0 else 1
        val delta = if (isLiked) -1 else 1
        writableDatabase.execSQL(
            "UPDATE posts SET isLiked = ?, likeCount = likeCount + ? WHERE id = ?",
            arrayOf(newLiked, delta, postId)
        )
        return !isLiked
    }

    private fun cursorToPost(cursor: android.database.Cursor): Post {
        return Post(
            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
            author = cursor.getString(cursor.getColumnIndexOrThrow("author")),
            avatarRes = cursor.getInt(cursor.getColumnIndexOrThrow("avatarRes")),
            content = cursor.getString(cursor.getColumnIndexOrThrow("content")),
            imageUri = cursor.getString(cursor.getColumnIndexOrThrow("imageUri")),
            topicName = cursor.getString(cursor.getColumnIndexOrThrow("topicName")),
            time = cursor.getLong(cursor.getColumnIndexOrThrow("time")),
            likeCount = cursor.getInt(cursor.getColumnIndexOrThrow("likeCount")),
            commentCount = cursor.getInt(cursor.getColumnIndexOrThrow("commentCount")),
            isLiked = cursor.getInt(cursor.getColumnIndexOrThrow("isLiked")) == 1,
            isAnonymous = cursor.getInt(cursor.getColumnIndexOrThrow("isAnonymous")) == 1,
            userId = cursor.getString(cursor.getColumnIndexOrThrow("userId"))
        )
    }

    private fun cursorToComment(cursor: android.database.Cursor): Comment {
        return Comment(
            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
            postId = cursor.getLong(cursor.getColumnIndexOrThrow("postId")),
            author = cursor.getString(cursor.getColumnIndexOrThrow("author")),
            content = cursor.getString(cursor.getColumnIndexOrThrow("content")),
            time = cursor.getLong(cursor.getColumnIndexOrThrow("time")),
            userId = cursor.getString(cursor.getColumnIndexOrThrow("userId"))
        )
    }

    private fun seedData(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        val posts = listOf(
            arrayOf("匿名墙", "0", "今天食堂二楼的麻辣烫太好吃了！强烈推荐番茄口味的，加个卤蛋绝了~", "", "首页", (now - 180000).toString(), "128", "32", "0", "1", "default_user"),
            arrayOf("小明同学", "0", "图书馆三楼靠窗的位置有人占座吗？我想过去自习，桌上有书但一直没人来。", "", "首页", (now - 900000).toString(), "45", "8", "0", "0", "default_user"),
            arrayOf("学姐说", "0", "期末考试周到了，大家加油复习！记得保证睡眠，别熬夜太晚。分享一下我的复习笔记，需要的同学私信我~", "", "首页", (now - 3600000).toString(), "256", "67", "0", "0", "default_user"),
            arrayOf("树洞", "0", "暗恋隔壁班那个每天穿白衬衫的男生已经一个学期了，有没有人知道他叫什么名字？", "", "首页", (now - 7200000).toString(), "89", "156", "0", "0", "default_user"),
            arrayOf("校园达人", "0", "推荐一个超好用的学习方法：费曼学习法。就是把你要学的知识讲给别人听，讲不清楚的地方就是你没理解透的。亲测有效！", "", "首页", (now - 10800000).toString(), "312", "45", "0", "0", "default_user"),
            arrayOf("毕业甩卖", "0", "大四毕业，大量教材低价出售！高数、线代、概率论、C语言、数据结构，全部5元一本，打包更优惠。", "", "交易", (now - 300000).toString(), "67", "23", "0", "0", "default_user"),
            arrayOf("求购", "0", "求一个二手的台灯，护眼的最好，宿舍用。有的同学联系我，价格好商量。", "", "交易", (now - 1200000).toString(), "12", "5", "0", "0", "default_user"),
            arrayOf("闲置转让", "0", "九成新的iPad Air，带Apple Pencil，因为买了Pro所以出掉。价格私聊，可以面交验货。", "", "交易", (now - 3600000).toString(), "89", "34", "0", "0", "default_user"),
            arrayOf("失物招领", "0", "在教学楼A座305教室捡到一副AirPods Pro，黑色充电盒。失主请到学生会办公室认领，带学生证。", "", "失物招领", (now - 600000).toString(), "56", "12", "0", "0", "default_user"),
            arrayOf("寻物启事", "0", "昨天下午在操场丢了一把粉色折叠伞，上面有小兔子图案。很重要，是妈妈送的生日礼物。看到请联系我！", "", "失物招领", (now - 7200000).toString(), "234", "78", "0", "0", "default_user"),
            arrayOf("表白墙", "0", "计算机学院2023级的李同学，我关注你很久了。每天在图书馆看到你认真学习的样子，真的很心动。希望有机会认识你。", "", "留言板", (now - 480000).toString(), "567", "234", "0", "0", "default_user"),
            arrayOf("树洞", "0", "今天英语课被老师点名回答问题，紧张到说了一句完全不沾边的话，全班都笑了。我现在只想找个地缝钻进去...", "", "留言板", (now - 1800000).toString(), "189", "56", "0", "0", "default_user"),
            arrayOf("建议箱", "0", "建议学校在宿舍楼下增加一个共享雨伞的架子，每次突然下雨都没伞用，太痛苦了！", "", "留言板", (now - 3600000).toString(), "423", "89", "0", "0", "default_user")
        )
        for (post in posts) {
            val cv = ContentValues().apply {
                put("author", post[0])
                put("avatarRes", post[1].toInt())
                put("content", post[2])
                put("imageUri", post[3].ifEmpty { null })
                put("topicName", post[4])
                put("time", post[5].toLong())
                put("likeCount", post[6].toInt())
                put("commentCount", post[7].toInt())
                put("isLiked", post[8].toInt())
                put("isAnonymous", post[9].toInt())
                put("userId", post[10])
            }
            db.insert("posts", null, cv)
        }
    }

    companion object {
        private const val DATABASE_NAME = "cape_database"
        private const val DATABASE_VERSION = 3

        private const val CREATE_USERS_TABLE = """
            CREATE TABLE users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE,
                password TEXT NOT NULL,
                nickname TEXT NOT NULL,
                bio TEXT DEFAULT '这个人很懒，什么都没写~',
                avatarRes INTEGER DEFAULT 0,
                phone TEXT DEFAULT ''
            )
        """

        private const val CREATE_POSTS_TABLE = """
            CREATE TABLE posts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                author TEXT NOT NULL,
                avatarRes INTEGER NOT NULL DEFAULT 0,
                content TEXT NOT NULL,
                imageUri TEXT,
                topicName TEXT NOT NULL,
                time INTEGER NOT NULL,
                likeCount INTEGER DEFAULT 0,
                commentCount INTEGER DEFAULT 0,
                isLiked INTEGER DEFAULT 0,
                isAnonymous INTEGER DEFAULT 0,
                userId TEXT DEFAULT 'default_user'
            )
        """

        private const val CREATE_COMMENTS_TABLE = """
            CREATE TABLE comments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                postId INTEGER NOT NULL,
                author TEXT NOT NULL,
                content TEXT NOT NULL,
                time INTEGER NOT NULL,
                userId TEXT DEFAULT 'default_user',
                FOREIGN KEY (postId) REFERENCES posts(id) ON DELETE CASCADE
            )
        """
    }
}
