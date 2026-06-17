package com.example.cape.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cape.data.Comment
import com.example.cape.data.DatabaseHelper
import com.example.cape.data.Post
import com.example.cape.data.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CapeViewModel(application: Application) : AndroidViewModel(application) {
    private val db = DatabaseHelper(application)
    private val prefs = application.getSharedPreferences("cape_prefs", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn

    private val _posts = MutableStateFlow<List<Post>>(emptyList())
    val posts: StateFlow<List<Post>> = _posts

    private val _currentPost = MutableStateFlow<Post?>(null)
    val currentPost: StateFlow<Post?> = _currentPost

    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError

    init {
        val savedUserId = prefs.getLong("user_id", -1L)
        if (savedUserId != -1L) {
            viewModelScope.launch(Dispatchers.IO) {
                val user = db.getUserById(savedUserId)
                _currentUser.value = user
                _isLoggedIn.value = user != null
            }
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = db.loginUser(username, password)
            if (user != null) {
                _currentUser.value = user
                _isLoggedIn.value = true
                _authError.value = null
                prefs.edit().putLong("user_id", user.id).apply()
            } else {
                _authError.value = "用户名或密码错误"
            }
        }
    }

    fun register(username: String, password: String, nickname: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = db.registerUser(username, password, nickname)
            if (id > 0) {
                _authError.value = null
                onResult(true)
            } else {
                _authError.value = "用户名已存在"
                onResult(false)
            }
        }
    }

    fun logout() {
        _currentUser.value = null
        _isLoggedIn.value = false
        prefs.edit().remove("user_id").apply()
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun updateProfile(nickname: String, bio: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = _currentUser.value ?: return@launch
            db.updateUserProfile(user.id, nickname, bio)
            _currentUser.value = db.getUserById(user.id)
        }
    }

    fun loadPosts(topicName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _posts.value = db.getPostsByTopic(topicName)
        }
    }

    fun loadPost(postId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            _currentPost.value = db.getPostById(postId)
            _comments.value = db.getComments(postId)
        }
    }

    fun toggleLike(postId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.toggleLike(postId)
            _currentPost.value = db.getPostById(postId)
        }
    }

    fun addComment(postId: Long, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = _currentUser.value
            val author = user?.nickname ?: "游客"
            val userId = user?.id?.toString() ?: "guest"
            db.insertComment(Comment(postId = postId, author = author, content = content, userId = userId))
            _comments.value = db.getComments(postId)
            _currentPost.value = db.getPostById(postId)
        }
    }

    fun createPost(content: String, topicName: String, isAnonymous: Boolean, imageUri: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val user = _currentUser.value
            val author = user?.nickname ?: "游客"
            val userId = user?.id?.toString() ?: "guest"
            db.insertPost(Post(
                author = author,
                content = content,
                imageUri = imageUri,
                topicName = topicName,
                isAnonymous = isAnonymous,
                userId = userId
            ))
        }
    }
}
