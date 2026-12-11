package com.example.social_network_application.Client.Xu_Ly;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.UI.PostCardFactory;
import com.example.social_network_application.Client.UI.PostComposerFactory;
import com.example.social_network_application.Client.UI.ProfilePageFactory;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.net.Socket;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Facade giữ nguyên public API cũ và ủy quyền sang các UI factory trong Client.UI.
 */
public class Xu_Ly_SK {

    public Xu_Ly_SK(Socket socket) throws IOException {
    }

    public record CommentItem(String id, String userId, String username, String avatarUrl, String content, String createdAt, boolean hidden) {
        public CommentItem(String id, String userId, String username, String avatarUrl, String content, String createdAt) {
            this(id, userId, username, avatarUrl, content, createdAt, false);
        }
    }

    public interface PostActions {
        void onSendComment(String postId, String content);
        void onEditPost(String postId, String newContent, String newImageUrl);
        void onDeletePost(String postId);

        default void onSendComment(String postId, String content, Runnable onSuccess, Consumer<String> onError) {
            onSendComment(postId, content);
            if (onSuccess != null) onSuccess.run();
        }

        default void onEditPost(String postId, String newContent, String newImageUrl, Runnable onSuccess, Consumer<String> onError) {
            onEditPost(postId, newContent, newImageUrl);
            if (onSuccess != null) onSuccess.run();
        }

        default void onDeletePost(String postId, Runnable onSuccess, Consumer<String> onError) {
            onDeletePost(postId);
            if (onSuccess != null) onSuccess.run();
        }

        default void onEditComment(String commentId, String newContent, Runnable onSuccess, Consumer<String> onError) {
            if (onSuccess != null) onSuccess.run();
        }

        default void onDeleteComment(String commentId, Runnable onSuccess, Consumer<String> onError) {
            if (onSuccess != null) onSuccess.run();
        }

        default void onToggleHideComment(String commentId, boolean hidden, Runnable onSuccess, Consumer<String> onError) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public static class PostViewHandle {
        private final PostCardFactory.PostViewHandle delegate;

        private PostViewHandle(PostCardFactory.PostViewHandle delegate) {
            this.delegate = delegate;
        }

        public VBox getPostBox() {
            return delegate.getPostBox();
        }

        public String getCurrentContent() {
            return delegate.getCurrentContent();
        }

        public String getCurrentImageUrl() {
            return delegate.getCurrentImageUrl();
        }

        public void updateContentAndImage(String newContent, String newImageUrl) {
            delegate.updateContentAndImage(newContent, newImageUrl);
        }

        public void setExpanded(boolean expand) {
            delegate.setExpanded(expand);
        }

        public void toggleExpanded() {
            delegate.toggleExpanded();
        }

        public void addComment(CommentItem item, boolean autoExpand) {
            delegate.addComment(toFactoryComment(item), autoExpand);
        }

        public void editComment(String commentId, String newContent) {
            delegate.editComment(commentId, newContent);
        }

        public void removeComment(String commentId) {
            delegate.removeComment(commentId);
        }

        public void setCommentHidden(String commentId, boolean hidden) {
            delegate.setCommentHidden(commentId, hidden);
        }
    }

    private static PostCardFactory.CommentItem toFactoryComment(CommentItem item) {
        return new PostCardFactory.CommentItem(
                item.id(),
                item.userId(),
                item.username(),
                item.avatarUrl(),
                item.content(),
                item.createdAt(),
                item.hidden()
        );
    }

    public static VBox createPostBox(String username, String avatarUrl, String contentText, String timeText, String postImageUrl) {
        return PostCardFactory.createPostBox(username, avatarUrl, contentText, timeText, postImageUrl);
    }

    public static PostViewHandle createPostView(
            String postId,
            String authorId,
            String currentUserId,
            String username,
            String avatarUrl,
            String contentText,
            String timeText,
            String postImageUrl,
            double imageFitWidth,
            List<CommentItem> initialComments,
            PostActions actions) {
        List<PostCardFactory.CommentItem> mappedComments = initialComments == null ? null :
                initialComments.stream().map(Xu_Ly_SK::toFactoryComment).collect(Collectors.toList());

        PostCardFactory.PostActions mappedActions = actions == null ? null : new PostCardFactory.PostActions() {
            @Override
            public void onSendComment(String pId, String content) {
                actions.onSendComment(pId, content);
            }

            @Override
            public void onEditPost(String pId, String newContent, String newImageUrl) {
                actions.onEditPost(pId, newContent, newImageUrl);
            }

            @Override
            public void onDeletePost(String pId) {
                actions.onDeletePost(pId);
            }

            @Override
            public void onSendComment(String pId, String content, Runnable onSuccess, Consumer<String> onError) {
                actions.onSendComment(pId, content, onSuccess, onError);
            }

            @Override
            public void onEditPost(String pId, String newContent, String newImageUrl, Runnable onSuccess, Consumer<String> onError) {
                actions.onEditPost(pId, newContent, newImageUrl, onSuccess, onError);
            }

            @Override
            public void onDeletePost(String pId, Runnable onSuccess, Consumer<String> onError) {
                actions.onDeletePost(pId, onSuccess, onError);
            }

            @Override
            public void onEditComment(String commentId, String newContent, Runnable onSuccess, Consumer<String> onError) {
                actions.onEditComment(commentId, newContent, onSuccess, onError);
            }

            @Override
            public void onDeleteComment(String commentId, Runnable onSuccess, Consumer<String> onError) {
                actions.onDeleteComment(commentId, onSuccess, onError);
            }

            @Override
            public void onToggleHideComment(String commentId, boolean hidden, Runnable onSuccess, Consumer<String> onError) {
                actions.onToggleHideComment(commentId, hidden, onSuccess, onError);
            }
        };

        return new PostViewHandle(PostCardFactory.createPostView(
                postId, authorId, currentUserId, username, avatarUrl,
                contentText, timeText, postImageUrl, imageFitWidth,
                mappedComments, mappedActions
        ));
    }

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts) {
        return ProfilePageFactory.createProfilePage(username, avatarPath, email, posts);
    }

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts, Runnable onLogout) {
        return ProfilePageFactory.createProfilePage(username, avatarPath, email, posts, onLogout);
    }

    public static VBox createAddPostBox(List<VBox> postList, VBox postContainer, String username, String id, String avatarPath, Chat_App_Controller controller) {
        return PostComposerFactory.createAddPostBox(postList, postContainer, username, id, avatarPath, controller);
    }
}
